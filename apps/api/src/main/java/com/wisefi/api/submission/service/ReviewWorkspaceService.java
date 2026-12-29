package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.text.BreakIterator;
import java.time.Instant;
import java.util.*;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.*;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.grading.service.AutomaticGradingService;
import com.wisefi.api.submission.dto.request.SaveReviewWorkspaceRequest;
import com.wisefi.api.submission.dto.response.ReviewWorkspace;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.*;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

@Service
public class ReviewWorkspaceService {
    private final TeacherSubmissionRepository submissions;
    private final AttemptRepository attempts;
    private final AttemptResultRepository results;
    private final AssignmentRepository assignments;
    private final ExamVersionRepository versions;
    private final UserRepository users;
    private final AutomaticResultView view;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ReviewWorkspaceService(TeacherSubmissionRepository submissions, AttemptRepository attempts,
            AttemptResultRepository results, AssignmentRepository assignments, ExamVersionRepository versions,
            UserRepository users, AutomaticResultView view, JdbcTemplate jdbc, ObjectMapper mapper) {
        this.submissions=submissions; this.attempts=attempts; this.results=results; this.assignments=assignments;
        this.versions=versions; this.users=users; this.view=view; this.jdbc=jdbc; this.mapper=mapper;
    }

    @Transactional(readOnly=true)
    public ReviewWorkspace get(long teacherId, long classId, long assignmentId, long attemptId) {
        var attempt = require(teacherId,classId,assignmentId,attemptId);
        var result = results.findById(attemptId).orElseThrow(() -> conflict("Bài nộp chưa có kết quả chấm."));
        var saved = stored(attemptId);
        if(saved != null) return withStatus(saved,result.getReviewStatus());
        var assignment=assignments.findById(assignmentId).orElseThrow();
        var exam=versions.findById(assignment.getExamVersionId()).orElseThrow();
        var automatic=view.read(result);
        var rawAnswers=mapper.readTree(attempt.getAnswers());
        var questions=mapper.readTree(exam.getQuestions());
        var criteria=exam.getExamLayout()==null ? List.<String>of() : mapper.readValue(exam.getExamLayout(),ExamLayout.class).writingCriteriaOrEmpty();
        var answers=new ArrayList<Answer>();
        var definitions=new ArrayList<Definition>();
        var reviewKeys=new HashMap<String,String>();
        BigDecimal possible=BigDecimal.ZERO;
        int reviewNumber=0;
        for(var q:questions) {
            String id=q.path("id").asString(); String text=rawAnswers.path(id).asString("");
            var item=automatic==null?null:automatic.details().items().get(id);
            boolean writing="ESSAY".equals(q.path("type").asString()) || item!=null && "review".equals(item.status());
            BigDecimal points=AutomaticGradingService.questionPoints(q); possible=possible.add(points);
            answers.add(new Answer(id,q.path("prompt").asString(),q.path("options").path(text).asString(text),sentences(id,text)));
            String reviewKey=writing && !text.isBlank()?"item_"+(++reviewNumber):null;
            if(reviewKey!=null) reviewKeys.put(reviewKey,id);
            addDefinitions(definitions,id,q.path("prompt").asString(),points,writing,criteria,
                    item==null?null:item.status(),reviewKey,result.getItemResults());
        }
        if(questions.isEmpty()) {
            if(!rawAnswers.has("__writing")) throw conflict("Bài nộp cũ chưa có bản chụp nội dung gốc để duyệt an toàn.");
            String text=rawAnswers.path("__writing").asString("");
            answers.add(new Answer("writing",exam.getInstructions(),text,sentences("writing",text)));
            possible=BigDecimal.ONE; reviewKeys.put("item_1","writing");
            addDefinitions(definitions,"writing","Bài viết",BigDecimal.ONE,true,criteria,text.isBlank()?"blank":"review","item_1",result.getItemResults());
        }
        var components=new ArrayList<Component>(); BigDecimal allocated=BigDecimal.ZERO;
        for(int i=0;i<definitions.size();i++) {
            var d=definitions.get(i);
            BigDecimal max=i==definitions.size()-1?BigDecimal.TEN.subtract(allocated):d.weight.multiply(BigDecimal.TEN).divide(possible,3,RoundingMode.DOWN);
            allocated=allocated.add(max);
            BigDecimal ai=d.ai==null?null:d.ai.multiply(max).divide(BigDecimal.TEN,3,RoundingMode.HALF_UP);
            components.add(new Component(d.id,d.label,max,ai,ai,d.editable));
        }
        var suggestions=new ArrayList<Suggestion>();
        if(automatic!=null) for(int i=0;i<automatic.feedback().size();i++) {
            var note=automatic.feedback().get(i); String sentenceId=null;
            String answerId=reviewKeys.get(note.reviewKey());
            if(answerId!=null && note.sentenceNumber()!=null) {
                String candidate=answerId+":"+note.sentenceNumber();
                if(answers.stream().flatMap(a->a.sentences().stream()).anyMatch(s->s.id().equals(candidate))) sentenceId=candidate;
            }
            suggestions.add(new Suggestion("ai-"+i,note.topic(),note.observation(),note.recommendation(),sentenceId,"pending",null));
        }
        BigDecimal legacyScore = result.getTeacherScore() != null && Set.of("approved", "sent").contains(result.getReviewStatus()) ? result.getTeacherScore() : null;
        return new ReviewWorkspace(0,result.getReviewStatus(),users.findById(attempt.getStudentId()).orElseThrow().getFullName(),
                attempt.getSubmittedAt(),exam.getTitle(),assignment.getMode(),alertCount(attemptId),answers,components,suggestions,List.of(),total(components),
                legacyScore,automatic==null?List.of():automatic.details().topics());
    }

    private void addDefinitions(List<Definition> out,String id,String prompt,BigDecimal points,boolean writing,
            List<String> criteria,String status,String key,String details) {
        if(!writing) {
            out.add(new Definition(id,prompt,points,"correct".equals(status)?BigDecimal.TEN:BigDecimal.ZERO,false)); return;
        }
        var labels=criteria.isEmpty()?List.of("Bài viết"):criteria;
        var scores=details==null?mapper.missingNode():mapper.readTree(details).path("rubricScores").path(key==null?"":key);
        for(int i=0;i<labels.size();i++) {
            BigDecimal ai="blank".equals(status)?BigDecimal.ZERO:scores.path(i).isNumber()?scores.path(i).decimalValue():null;
            out.add(new Definition(id+":criterion:"+i,labels.get(i),points.divide(BigDecimal.valueOf(labels.size()),12,RoundingMode.HALF_UP),ai,true));
        }
    }
    private record Definition(String id,String label,BigDecimal weight,BigDecimal ai,boolean editable) {}

    public static List<Sentence> sentences(String id,String text) {
        var result=new ArrayList<Sentence>(); var splitter=BreakIterator.getSentenceInstance(Locale.ENGLISH);
        splitter.setText(text); int start=splitter.first(); int end;
        while((end=splitter.next())!=BreakIterator.DONE) {
            String value=text.substring(start,end); start=end;
            if(!value.isBlank()) result.add(new Sentence(id+":"+(result.size()+1),result.size()+1,value));
        }
        return result;
    }

    @Transactional
    public ReviewWorkspace save(long teacherId,long classId,long assignmentId,long attemptId,SaveReviewWorkspaceRequest request) {
        require(teacherId,classId,assignmentId,attemptId);
        var result=results.findByIdWithLock(attemptId).orElseThrow(()->conflict("Chưa có kết quả chấm."));
        if("sent".equals(result.getReviewStatus())) throw conflict("Kết quả đã công bố không thể chỉnh sửa.");
        var automatic = view.read(result);
        if(!"ready".equals(result.getGradingStatus()) || automatic != null && "queued".equals(automatic.analysisStatus())) throw conflict("Vui lòng chờ AI hoàn tất trước khi lưu.");
        var current=get(teacherId,classId,assignmentId,attemptId);
        if(!"exam".equals(current.mode())) throw conflict("Luồng duyệt áp dụng cho bài thi; kết quả ôn tập được công bố tự động.");
        if(request.version()!=current.version()) throw conflict("Bài đã thay đổi. Tải lại trước khi lưu.");
        var known=new HashSet<String>(); var components=new ArrayList<Component>();
        for(var c:current.components()) {
            known.add(c.id()); var score=request.scores().containsKey(c.id())?request.scores().get(c.id()):c.score();
            if(score!=null && (score.signum()<0 || score.compareTo(c.maxScore())>0 || score.stripTrailingZeros().scale()>3)) throw bad("Điểm phải trong giới hạn tiêu chí và tối đa 3 chữ số thập phân.");
            if(!c.editable() && (score==null || c.score()==null || score.compareTo(c.score())!=0)) throw bad("Không thể sửa điểm câu được chấm tự động.");
            components.add(new Component(c.id(),c.label(),c.maxScore(),c.aiScore(),score,c.editable()));
        }
        if(!known.containsAll(request.scores().keySet())) throw bad("Tiêu chí không thuộc bài nộp.");
        var sentenceIds=new HashSet<String>(); current.answers().forEach(a->a.sentences().forEach(s->sentenceIds.add(s.id())));
        var commentIds=new HashSet<String>();
        for(var c:request.comments()) {
            if(c==null || c.id()==null || c.id().isBlank() || c.id().length()>100 || !commentIds.add(c.id()) || !sentenceIds.contains(c.sentenceId()) || c.text()==null || c.text().isBlank() || c.text().length()>4000) throw bad("Nhận xét phải gắn với câu hợp lệ và dài tối đa 4000 ký tự.");
        }
        var resolutions=new HashMap<String,SaveReviewWorkspaceRequest.Resolution>();
        for(var r:request.suggestions()) if(r==null || resolutions.put(r.id(),r)!=null) throw bad("Gợi ý bị trùng.");
        var suggestions=new ArrayList<Suggestion>();
        for(var s:current.suggestions()) {
            var r=resolutions.remove(s.id()); if(r==null) throw bad("Thiếu trạng thái gợi ý AI.");
            if(!Set.of("pending","accepted","edited","rejected").contains(r.resolution())) throw bad("Trạng thái gợi ý không hợp lệ.");
            if("edited".equals(r.resolution()) && (r.editedText()==null || r.editedText().isBlank() || r.editedText().length()>4000)) throw bad("Nhập nội dung gợi ý đã sửa (tối đa 4000 ký tự).");
            suggestions.add(new Suggestion(s.id(),s.topic(),s.observation(),s.recommendation(),s.sentenceId(),r.resolution(),"edited".equals(r.resolution())?r.editedText():null));
        }
        if(!resolutions.isEmpty()) throw bad("Gợi ý không thuộc bài nộp.");
        int pending=(int)suggestions.stream().filter(s->"pending".equals(s.resolution())).count();
        BigDecimal total=total(components);
        if(request.markReviewed() && (total==null || pending>0)) throw bad("Cần nhập đủ điểm và xử lý các gợi ý trước khi duyệt.");
        long revision=current.version()+1; Instant now=Instant.now();
        var next=new ReviewWorkspace(revision,request.markReviewed()?"approved":"pending_review",current.studentName(),current.submittedAt(),current.assignmentTitle(),current.mode(),current.proctorAlertCount(),current.answers(),components,suggestions,List.copyOf(request.comments()),total,null,current.topicAnalysis());
        auditChanges(attemptId,teacherId,revision,current,next,now);
        if(current.version()==0) jdbc.update("insert into submission_review_workspaces(attempt_id,revision,pending_count,workspace_data,updated_at) values(?,?,?,?,?)",attemptId,revision,pending,mapper.writeValueAsString(next),Timestamp.from(now));
        else jdbc.update("update submission_review_workspaces set revision=?,pending_count=?,workspace_data=?,updated_at=? where attempt_id=?",revision,pending,mapper.writeValueAsString(next),Timestamp.from(now),attemptId);
        if(request.markReviewed()) result.approve(total,now); else result.resetTeacherReview();
        return next;
    }

    private void auditChanges(long attempt,long teacher,long revision,ReviewWorkspace before,ReviewWorkspace after,Instant now) {
        for(int i=0;i<before.components().size();i++) audit(attempt,teacher,revision,"score:"+before.components().get(i).id(),before.components().get(i).score(),after.components().get(i).score(),now);
        var old=new HashMap<String,Comment>(); before.comments().forEach(c->old.put(c.id(),c));
        for(var c:after.comments()) audit(attempt,teacher,revision,"comment:"+c.id(),old.remove(c.id()),c,now);
        old.values().forEach(c->audit(attempt,teacher,revision,"comment:"+c.id(),c,null,now));
        for(int i=0;i<before.suggestions().size();i++) audit(attempt,teacher,revision,"suggestion:"+before.suggestions().get(i).id(),before.suggestions().get(i),after.suggestions().get(i),now);
        audit(attempt,teacher,revision,"status",before.reviewStatus(),after.reviewStatus(),now);
    }
    private void audit(long attempt,long teacher,long revision,String target,Object before,Object after,Instant now) {
        if(!Objects.equals(before,after)) jdbc.update("insert into submission_review_audit(attempt_id,teacher_id,revision,target,before_value,after_value,changed_at) values(?,?,?,?,?,?,?)",attempt,teacher,revision,target,mapper.writeValueAsString(before),mapper.writeValueAsString(after),Timestamp.from(now));
    }
    @Transactional(readOnly=true)
    public Map<String,Object> studentComments(long studentId,long assignmentId) {
        var attempt=attempts.findByAssignmentIdAndStudentId(assignmentId,studentId).filter(AttemptEntity::isFinalized).orElseThrow(()->notFound());
        var result=results.findById(attempt.getId()).filter(r->"sent".equals(r.getReviewStatus())).orElseThrow(()->notFound());
        var saved=stored(attempt.getId());
        if(saved==null) return Map.of("answers",List.of(),"comments",List.of(),"suggestions",List.of());
        return Map.of("answers",saved.answers(),"comments",saved.comments(),"suggestions",saved.suggestions().stream().filter(s->Set.of("accepted","edited").contains(s.resolution()))
                .map(s->"edited".equals(s.resolution()) ? new Suggestion(s.id(),s.topic(),"",s.editedText(),s.sentenceId(),s.resolution(),s.editedText()) : s).toList());
    }
    private AttemptEntity require(long teacher,long classId,long assignment,long attemptId) {
        if(!submissions.ownsAssignment(teacher,classId,assignment)) throw notFound();
        return attempts.findById(attemptId).filter(a->a.getAssignmentId()==assignment && a.isFinalized()).orElseThrow(()->notFound());
    }
    private ReviewWorkspace stored(long id) {
        return jdbc.query("select workspace_data from submission_review_workspaces where attempt_id=?",(rs,n)->mapper.readValue(rs.getString(1),ReviewWorkspace.class),id).stream().findFirst().orElse(null);
    }
    private ReviewWorkspace withStatus(ReviewWorkspace w,String status) {
        return new ReviewWorkspace(w.version(),status,w.studentName(),w.submittedAt(),w.assignmentTitle(),w.mode(),w.proctorAlertCount(),w.answers(),w.components(),w.suggestions(),w.comments(),w.totalScore(),w.legacyTeacherScore(),w.topicAnalysis());
    }
    public static BigDecimal total(List<Component> components) {
        if(components.isEmpty() || components.stream().anyMatch(c->c.score()==null)) return null;
        return components.stream().map(Component::score).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(3,RoundingMode.HALF_UP);
    }
    private int alertCount(long id) {
        return submissions.findProctorEventsByAttemptIds(List.of(id)).stream().mapToInt(e->isAlert(e.eventType())?1:0).sum();
    }
    public static boolean isAlert(String type) {
        return Set.of("tab_hidden","focus_lost","fullscreen_exited","share_stopped","share_interrupted","face_not_detected","multiple_faces","eyes_closed","eyes_not_detected","head_turned_away","gaze_away","camera_stopped","camera_interrupted").contains(type);
    }
    private static ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy bài nộp.");}
    private static ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}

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
import com.wisefi.api.submission.dto.response.ReviewAuditResponse;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.*;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.notification.service.NotificationService;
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
    private final NotificationService notifications;

    public ReviewWorkspaceService(TeacherSubmissionRepository submissions, AttemptRepository attempts,
            AttemptResultRepository results, AssignmentRepository assignments, ExamVersionRepository versions,
            UserRepository users, AutomaticResultView view, JdbcTemplate jdbc, ObjectMapper mapper) {
        this(submissions, attempts, results, assignments, versions, users, view, jdbc, mapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ReviewWorkspaceService(TeacherSubmissionRepository submissions, AttemptRepository attempts,
            AttemptResultRepository results, AssignmentRepository assignments, ExamVersionRepository versions,
            UserRepository users, AutomaticResultView view, JdbcTemplate jdbc, ObjectMapper mapper,
            NotificationService notifications) {
        this.submissions=submissions; this.attempts=attempts; this.results=results; this.assignments=assignments;
        this.versions=versions; this.users=users; this.view=view; this.jdbc=jdbc; this.mapper=mapper;
        this.notifications=notifications;
    }

    @Transactional(readOnly=true)
    public ReviewWorkspace get(long teacherId, long classId, long assignmentId, long attemptId) {
        var attempt = require(teacherId,classId,assignmentId,attemptId);
        var result = results.findById(attemptId).orElseThrow(() -> conflict("Bài nộp chưa có kết quả chấm."));
        var assignment=assignments.findById(assignmentId).orElseThrow();
        var exam=versions.findById(assignment.getExamVersionId()).orElseThrow();
        var questions=mapper.readTree(exam.getQuestions());
        var layout=exam.getExamLayout()==null ? null : mapper.readValue(exam.getExamLayout(),ExamLayout.class);
        var automatic=view.read(result);
        var saved = stored(attemptId);
        if(saved != null) return withStatus(withStructure(saved,questions,layout,automatic),result.getReviewStatus());
        var rawAnswers=mapper.readTree(attempt.getAnswers());
        var criteria=layout==null ? List.<String>of() : layout.writingCriteriaOrEmpty();
        var answers=new ArrayList<Answer>();
        var definitions=new ArrayList<Definition>();
        var reviewKeys=new HashMap<String,String>();
        BigDecimal possible=BigDecimal.ZERO;
        int reviewNumber=0;
        int questionNumber=0;
        for(var q:questions) {
            questionNumber++;
            String id=q.path("id").asString(); String text=rawAnswers.path(id).asString("");
            String topic=q.path("topic").asString("Tiếng Anh");
            String type=q.path("type").asString("MULTIPLE_CHOICE");
            var item=automatic==null?null:automatic.details().items().get(id);
            boolean writing=isWrittenQuestion(type);
            BigDecimal points=AutomaticGradingService.questionPoints(q); possible=possible.add(points);
            answers.add(new Answer(id,q.path("prompt").asString(),q.path("options").path(text).asString(text),
                    sentences(id,text),sectionLabel(layout,questionNumber,topic),topic,item==null?"review":item.status(),
                    type));
            String reviewKey=writing && !text.isBlank()?"item_"+(++reviewNumber):null;
            if(reviewKey!=null) reviewKeys.put(reviewKey,id);
            addDefinitions(definitions,id,q.path("prompt").asString(),points,writing,criteria,
                    item==null?null:item.status(),reviewKey,result.getItemResults());
        }
        if(questions.isEmpty()) {
            if(!rawAnswers.has("__writing")) throw conflict("Bài nộp cũ chưa có bản chụp nội dung gốc để duyệt an toàn.");
            String text=rawAnswers.path("__writing").asString("");
            var writingItem=automatic==null?null:automatic.details().items().get("writing");
            answers.add(new Answer("writing",exam.getInstructions(),text,sentences("writing",text),"Writing","Writing",
                    writingItem==null?"review":writingItem.status(),"ESSAY"));
            possible=BigDecimal.ONE; reviewKeys.put("item_1","writing");
            addDefinitions(definitions,"writing","Bài viết",BigDecimal.ONE,true,criteria,text.isBlank()?"blank":"review","item_1",result.getItemResults());
        }
        var components=new ArrayList<Component>(); BigDecimal allocated=BigDecimal.ZERO;
        for(int i=0;i<definitions.size();i++) {
            var d=definitions.get(i);
            BigDecimal max=i==definitions.size()-1?BigDecimal.TEN.subtract(allocated):d.weight.multiply(BigDecimal.TEN).divide(possible,3,RoundingMode.DOWN);
            allocated=allocated.add(max);
            BigDecimal ai=d.ai==null?null:d.ai.multiply(max).divide(BigDecimal.TEN,3,RoundingMode.HALF_UP);
            components.add(new Component(d.id,d.label,max,ai,ai,d.editable,!d.editable));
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
                legacyScore,automatic==null?List.of():automatic.details().topics(),false);
    }

    private void addDefinitions(List<Definition> out,String id,String prompt,BigDecimal points,boolean writing,
            List<String> criteria,String status,String key,String details) {
        if(!writing) {
            out.add(new Definition(id,prompt,points,"correct".equals(status)?BigDecimal.TEN:BigDecimal.ZERO,false)); return;
        }
        var labels=criteria.isEmpty()?List.of("Bài viết"):criteria;
        var scores=details==null?mapper.missingNode():mapper.readTree(details).path("rubricScores").path(key==null?"":key);
        for(int i=0;i<labels.size();i++) {
            BigDecimal ai="blank".equals(status)?BigDecimal.ZERO:scores.path(i).isNumber()?scores.path(i).decimalValue():
                    "correct".equals(status)?BigDecimal.TEN:"incorrect".equals(status)?BigDecimal.ZERO:null;
            out.add(new Definition(id+":criterion:"+i,labels.get(i),points.divide(BigDecimal.valueOf(labels.size()),12,RoundingMode.HALF_UP),ai,true));
        }
    }
    private boolean isWrittenQuestion(String type) {
        return !Set.of("MULTIPLE_CHOICE","TRUE_FALSE").contains(type);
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
        return saveInternal(teacherId,classId,assignmentId,attemptId,request,false);
    }

    @Transactional
    public ReviewWorkspace correctAfterRelease(long teacherId,long classId,long assignmentId,long attemptId,SaveReviewWorkspaceRequest request) {
        return saveInternal(teacherId,classId,assignmentId,attemptId,request,true);
    }

    private ReviewWorkspace saveInternal(long teacherId,long classId,long assignmentId,long attemptId,SaveReviewWorkspaceRequest request,boolean correction) {
        require(teacherId,classId,assignmentId,attemptId);
        var result=results.findByIdWithLock(attemptId).orElseThrow(()->conflict("Grading result is missing."));
        boolean released="sent".equals(result.getReviewStatus());
        if(released != correction) throw conflict("Use the matching review or post-release correction operation.");
        var automatic = view.read(result);
        if(!"ready".equals(result.getGradingStatus()) || automatic != null && "queued".equals(automatic.analysisStatus())) throw conflict("Wait for AI grading to finish before saving.");
        var current=get(teacherId,classId,assignmentId,attemptId);
        if(!"exam".equals(current.mode())) throw conflict("This review workflow applies to exams only.");
        if(request.version()!=current.version()) throw conflict("The submission changed. Reload before saving.");
        var known=new HashSet<String>(); var components=new ArrayList<Component>();
        for(var c:current.components()) {
            known.add(c.id()); var score=request.scores().containsKey(c.id())?request.scores().get(c.id()):c.score();
            if(score!=null && (score.signum()<0 || score.compareTo(c.maxScore())>0 || score.stripTrailingZeros().scale()>3)) throw bad("Component score is outside its valid range.");
            if(!c.editable() && (score==null || c.score()==null || score.compareTo(c.score())!=0)) throw bad("Automatically graded scores cannot be edited.");
            components.add(new Component(c.id(),c.label(),c.maxScore(),c.aiScore(),score,c.editable(),request.confirmedComponentIds().contains(c.id())));
        }
        if(!known.containsAll(request.scores().keySet()) || !known.containsAll(request.confirmedComponentIds())) throw bad("A component does not belong to this submission.");
        var sentenceIds=new HashSet<String>(); current.answers().forEach(a->a.sentences().forEach(s->sentenceIds.add(s.id())));
        var commentIds=new HashSet<String>();
        for(var c:request.comments()) {
            if(c==null || c.id()==null || c.id().isBlank() || c.id().length()>100 || !commentIds.add(c.id()) || c.sentenceId()!=null && !sentenceIds.contains(c.sentenceId()) || c.text()==null || c.text().isBlank() || c.text().length()>4000) throw bad("Comments must use a valid sentence anchor when provided and be at most 4000 characters.");
        }
        var resolutions=new HashMap<String,SaveReviewWorkspaceRequest.Resolution>();
        for(var r:request.suggestions()) if(r==null || resolutions.put(r.id(),r)!=null) throw bad("Duplicate AI suggestion resolution.");
        var suggestions=new ArrayList<Suggestion>();
        for(var s:current.suggestions()) {
            var r=resolutions.remove(s.id()); if(r==null) throw bad("Missing AI suggestion resolution.");
            if(!Set.of("pending","accepted","edited","rejected").contains(r.resolution())) throw bad("Invalid AI suggestion resolution.");
            if("edited".equals(r.resolution()) && (r.editedText()!=null && r.editedText().length()>4000 || correction && (r.editedText()==null || r.editedText().isBlank()))) throw bad("Edited feedback is invalid or exceeds 4000 characters.");
            suggestions.add(new Suggestion(s.id(),s.topic(),s.observation(),s.recommendation(),s.sentenceId(),r.resolution(),"edited".equals(r.resolution())?r.editedText():null));
        }
        if(!resolutions.isEmpty()) throw bad("An AI suggestion does not belong to this submission.");
        int pending=(int)suggestions.stream().filter(s->"pending".equals(s.resolution())).count();
        BigDecimal total=total(components);
        boolean allConfirmed=components.stream().allMatch(c->validScore(c) && c.confirmed());
        if(request.markReviewed() && (total==null || !allConfirmed || pending>0 || suggestions.isEmpty() && request.comments().isEmpty() && !request.feedbackConfirmed())) throw bad("Confirm every component score and finish feedback review before release.");
        if(correction && request.markReviewed()) throw bad("A post-release correction cannot change release state.");
        if(correction && total==null) throw bad("A post-release correction must keep every component score valid.");
        if(correction && (request.correctionReason()==null || request.correctionReason().isBlank())) throw bad("A reason is required for a post-release correction.");
        boolean changed = components.stream().anyMatch(next -> current.components().stream()
                .filter(old -> old.id().equals(next.id())).anyMatch(old -> !Objects.equals(old.score(), next.score())))
                || !request.comments().equals(current.comments())
                || suggestions.stream().anyMatch(next -> current.suggestions().stream()
                        .filter(old -> old.id().equals(next.id())).anyMatch(old -> !Objects.equals(old, next)))
                || request.feedbackConfirmed()!=current.feedbackConfirmed();
        if(correction && !changed) throw bad("Change a score or comment before saving a correction.");
        long revision=current.version()+1; Instant now=Instant.now();
        String nextStatus=correction?"sent":request.markReviewed()?"approved":"pending_review";
        var next=new ReviewWorkspace(revision,nextStatus,current.studentName(),current.submittedAt(),current.assignmentTitle(),current.mode(),current.proctorAlertCount(),current.answers(),components,suggestions,List.copyOf(request.comments()),total,null,current.topicAnalysis(),request.feedbackConfirmed());
        auditChanges(attemptId,teacherId,revision,current,next,now,correction?request.correctionReason().trim():null);
        if(current.version()==0) jdbc.update("insert into submission_review_workspaces(attempt_id,revision,pending_count,workspace_data,updated_at) values(?,?,?,?,?)",attemptId,revision,pending,mapper.writeValueAsString(next),Timestamp.from(now));
        else jdbc.update("update submission_review_workspaces set revision=?,pending_count=?,workspace_data=?,updated_at=? where attempt_id=?",revision,pending,mapper.writeValueAsString(next),Timestamp.from(now),attemptId);
        if(correction) result.correctPublishedScore(total,now);
        else if(request.markReviewed()) result.approve(total,now); else result.resetTeacherReview();
        if(correction && notifications!=null) notifications.notifyResultUpdated(attemptId,revision);
        if(correction) jdbc.update("insert into submission_review_audit(attempt_id,teacher_id,revision,target,before_value,after_value,changed_at,reason) values(?,?,?,'correction-reason',null,?,?,?)",
                attemptId,teacherId,revision,mapper.writeValueAsString(request.correctionReason().trim()),Timestamp.from(now),request.correctionReason().trim());
        return next;
    }

    @Transactional(readOnly=true)
    public Verification verifyForRelease(long teacherId,long classId,long assignmentId,long attemptId) {
        var workspace=get(teacherId,classId,assignmentId,attemptId);
        for(var component:workspace.components()) {
            if(!validScore(component)) return new Verification(false,component.id(),component.label()+" — enter a valid score before release.");
            if(!component.confirmed()) return new Verification(false,component.id(),component.label()+" — confirm this component score before release.");
        }
        for(var suggestion:workspace.suggestions()) {
            if("pending".equals(suggestion.resolution())) return new Verification(false,"suggestion:"+suggestion.id(),suggestion.topic()+" — resolve this AI feedback suggestion before release.");
            if("edited".equals(suggestion.resolution()) && (suggestion.editedText()==null || suggestion.editedText().isBlank())) return new Verification(false,"suggestion:"+suggestion.id(),suggestion.topic()+" — enter the edited feedback before release.");
        }
        if(workspace.suggestions().isEmpty() && workspace.comments().isEmpty() && !workspace.feedbackConfirmed()) return new Verification(false,"feedback-empty","Add a teacher comment or confirm the feedback section is empty before release.");
        if(workspace.components().isEmpty()) return new Verification(false,"components","This submission has no score components to confirm.");
        return new Verification(true,null,null);
    }
    public record Verification(boolean verified,String firstIncompleteId,String message) {}
    private static boolean validScore(Component c) { return c.score()!=null && c.maxScore()!=null && c.score().signum()>=0 && c.score().compareTo(c.maxScore())<=0; }
    private void auditChanges(long attempt,long teacher,long revision,ReviewWorkspace before,ReviewWorkspace after,Instant now,String reason) {
        for(int i=0;i<before.components().size();i++) audit(attempt,teacher,revision,"score:"+before.components().get(i).id(),before.components().get(i).score(),after.components().get(i).score(),now,reason);
        audit(attempt,teacher,revision,"component-confirmations",before.components().stream().map(Component::confirmed).toList(),after.components().stream().map(Component::confirmed).toList(),now,reason);
        audit(attempt,teacher,revision,"feedback-confirmed",before.feedbackConfirmed(),after.feedbackConfirmed(),now,reason);
        var old=new HashMap<String,Comment>(); before.comments().forEach(c->old.put(c.id(),c));
        for(var c:after.comments()) audit(attempt,teacher,revision,"comment:"+c.id(),old.remove(c.id()),c,now,reason);
        old.values().forEach(c->audit(attempt,teacher,revision,"comment:"+c.id(),c,null,now,reason));
        for(int i=0;i<before.suggestions().size();i++) audit(attempt,teacher,revision,"suggestion:"+before.suggestions().get(i).id(),before.suggestions().get(i),after.suggestions().get(i),now,reason);
        audit(attempt,teacher,revision,"status",before.reviewStatus(),after.reviewStatus(),now,reason);
    }
    private void audit(long attempt,long teacher,long revision,String target,Object before,Object after,Instant now,String reason) {
        if(!Objects.equals(before,after)) jdbc.update("insert into submission_review_audit(attempt_id,teacher_id,revision,target,before_value,after_value,changed_at,reason) values(?,?,?,?,?,?,?,?)",attempt,teacher,revision,target,mapper.writeValueAsString(before),mapper.writeValueAsString(after),Timestamp.from(now),reason);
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
    @Transactional(readOnly=true)
    public ReviewAuditResponse audit(long teacherId,long classId,long assignmentId,long attemptId) {
        require(teacherId,classId,assignmentId,attemptId);
        var rows=jdbc.query("select id,revision,target,before_value,after_value,changed_at,teacher_id,reason from submission_review_audit where attempt_id=? order by revision,id",
                (rs,n)->new ReviewAuditResponse.Entry(rs.getLong("id"),rs.getLong("revision"),rs.getString("target"),
                        rs.getString("before_value")==null?null:mapper.readTree(rs.getString("before_value")),
                        rs.getString("after_value")==null?null:mapper.readTree(rs.getString("after_value")),
                        rs.getTimestamp("changed_at").toInstant(),rs.getLong("teacher_id"),rs.getString("reason")),attemptId);
        return new ReviewAuditResponse(rows);
    }
    private AttemptEntity require(long teacher,long classId,long assignment,long attemptId) {
        if(!submissions.ownsAssignment(teacher,classId,assignment)) throw notFound();
        return attempts.findById(attemptId).filter(a->a.getAssignmentId()==assignment && a.isFinalized()).orElseThrow(()->notFound());
    }
    private ReviewWorkspace stored(long id) {
        return jdbc.query("select workspace_data from submission_review_workspaces where attempt_id=?",(rs,n)->mapper.readValue(rs.getString(1),ReviewWorkspace.class),id).stream().findFirst().orElse(null);
    }
    private ReviewWorkspace withStructure(ReviewWorkspace workspace, JsonNode questions, ExamLayout layout,
            com.wisefi.api.grading.dto.AutomaticResult automatic) {
        var hydratedAnswers=workspace.answers().stream().map(answer -> {
            if (answer.section()!=null && answer.topic()!=null && answer.status()!=null && answer.type()!=null) return answer;
            int number=0;
            for (var question:questions) {
                number++;
                if (answer.id().equals(question.path("id").asString())) {
                    String topic=question.path("topic").asString("Tiếng Anh");
                    var item=automatic==null || automatic.details()==null ? null : automatic.details().items().get(answer.id());
                    return new Answer(answer.id(),answer.prompt(),answer.text(),answer.sentences(),
                            sectionLabel(layout,number,topic),topic,item==null?answer.status():item.status(),
                            question.path("type").asString("MULTIPLE_CHOICE"));
                }
            }
            var item=automatic==null || automatic.details()==null ? null : automatic.details().items().get(answer.id());
            return new Answer(answer.id(),answer.prompt(),answer.text(),answer.sentences(),"Writing","Writing",
                    item==null?answer.status():item.status(),answer.type()==null?"ESSAY":answer.type());
        }).toList();
        var components=workspace.components().stream().map(component -> {
            String questionId=component.id().split(":criterion:",2)[0];
            boolean written=false;
            for (var question:questions) {
                if (questionId.equals(question.path("id").asString())) {
                    written=isWrittenQuestion(question.path("type").asString("MULTIPLE_CHOICE"));
                    break;
                }
            }
            if (questionId.equals("writing")) written=true;
            return new Component(component.id(),component.label(),component.maxScore(),component.aiScore(),component.score(),
                    written,component.confirmed() || !written);
        }).toList();
        return new ReviewWorkspace(workspace.version(),workspace.reviewStatus(),workspace.studentName(),workspace.submittedAt(),
                workspace.assignmentTitle(),workspace.mode(),workspace.proctorAlertCount(),hydratedAnswers,components,
                workspace.suggestions(),workspace.comments(),workspace.totalScore(),workspace.legacyTeacherScore(),
                workspace.topicAnalysis(),workspace.feedbackConfirmed());
    }
    private String sectionLabel(ExamLayout layout, int questionNumber, String fallback) {
        if (layout==null || layout.sections()==null) return fallback;
        return layout.sections().stream()
                .filter(section -> questionNumber>=section.firstQuestion() && questionNumber<=section.lastQuestion())
                .map(section -> section.part() + " · " + section.title()).findFirst().orElse(fallback);
    }
    private ReviewWorkspace withStatus(ReviewWorkspace w,String status) {
        return new ReviewWorkspace(w.version(),status,w.studentName(),w.submittedAt(),w.assignmentTitle(),w.mode(),w.proctorAlertCount(),w.answers(),w.components(),w.suggestions(),w.comments(),w.totalScore(),w.legacyTeacherScore(),w.topicAnalysis(),w.feedbackConfirmed());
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

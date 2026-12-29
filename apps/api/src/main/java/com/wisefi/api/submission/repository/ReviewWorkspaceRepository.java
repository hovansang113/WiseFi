package com.wisefi.api.submission.repository;

import java.util.Set;
import java.util.HashSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
public class ReviewWorkspaceRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public ReviewWorkspaceRepository(JdbcTemplate jdbc,ObjectMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}
    public Set<Long> flagged(long assignmentId) {
        var flagged=new HashSet<Long>();
        jdbc.query("""
            select a.id,w.pending_count,r.topic_analysis
            from attempts a join attempt_results r on r.attempt_id=a.id
            left join submission_review_workspaces w on w.attempt_id=a.id
            where a.assignment_id=? and a.status in ('submitted','timed_out') and r.review_status='pending_review'
            """, rs -> {
                int count=rs.getInt(2); boolean absent=rs.wasNull(); String notes=rs.getString(3);
                if(count>0 || absent && notes!=null && mapper.readTree(notes).size()>0) flagged.add(rs.getLong(1));
            },assignmentId);
        return flagged;
    }
    public boolean exists(long attemptId) {
        return jdbc.queryForObject("select count(*) from submission_review_workspaces where attempt_id=?",Integer.class,attemptId)>0;
    }
    public void auditLegacyScore(long attemptId,long teacherId,java.math.BigDecimal before,java.math.BigDecimal after) {
        if(before==null || before.compareTo(after)!=0) jdbc.update("insert into submission_review_audit(attempt_id,teacher_id,revision,target,before_value,after_value,changed_at) values(?,?,0,'total-score',?,?,?)",attemptId,teacherId,mapper.writeValueAsString(before),mapper.writeValueAsString(after),java.sql.Timestamp.from(java.time.Instant.now()));
    }
    public java.util.List<com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote> publishedFeedback(long attemptId) {
        var saved=jdbc.query("select workspace_data from submission_review_workspaces where attempt_id=?",(rs,n)->mapper.readValue(rs.getString(1),com.wisefi.api.submission.dto.response.ReviewWorkspace.class),attemptId).stream().findFirst();
        if(saved.isEmpty()) return null;
        return saved.get().suggestions().stream().filter(s->Set.of("accepted","edited").contains(s.resolution()))
                .map(s->new com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote(s.topic(),"edited".equals(s.resolution())?"":s.observation(),"edited".equals(s.resolution())?s.editedText():s.recommendation())).toList();
    }
}

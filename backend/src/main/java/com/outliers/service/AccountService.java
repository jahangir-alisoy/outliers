package com.outliers.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountService {
    private static final String USER_ID = "id";
    private static final List<String> DELETE_STATEMENTS = List.of(
            "delete from submission_links where submission_id in (select s.id from submissions s join tasks t on t.id = s.task_id where t.mentor_id = :id or t.mentee_id = :id)",
            "delete from submission_files where submission_id in (select s.id from submissions s join tasks t on t.id = s.task_id where t.mentor_id = :id or t.mentee_id = :id)",
            "delete from submissions where task_id in (select id from tasks where mentor_id = :id or mentee_id = :id)",
            "delete from tasks where mentor_id = :id or mentee_id = :id",
            "update goals set created_by_id = mentee_id where created_by_id = :id and mentee_id <> :id",
            "update tasks set goal_id = null where goal_id in (select id from goals where mentee_id = :id)",
            "delete from goals where mentee_id = :id",
            "update posts set highlight_by_id = null where highlight_by_id = :id",
            "delete from achievements where mentee_id = :id or mentor_id = :id",
            "delete from comments where parent_id in (select id from comments where author_id = :id or post_id in (select id from posts where author_id = :id))",
            "delete from comments where author_id = :id or post_id in (select id from posts where author_id = :id)",
            "delete from post_likes where user_id = :id or post_id in (select id from posts where author_id = :id)",
            "delete from post_viewers where user_id = :id or post_id in (select id from posts where author_id = :id)",
            "delete from post_files where post_id in (select id from posts where author_id = :id)",
            "delete from post_links where post_id in (select id from posts where author_id = :id)",
            "delete from posts where author_id = :id",
            "delete from messages where sender_id = :id or recipient_id = :id",
            "delete from step_completions where user_id = :id or step_id in (select s.id from event_steps s join events e on e.id = s.event_id where e.owner_id = :id)",
            "delete from event_update_files where update_id in (select u.id from event_updates u join events e on e.id = u.event_id where u.author_id = :id or e.owner_id = :id)",
            "delete from event_updates where author_id = :id or event_id in (select id from events where owner_id = :id)",
            "delete from event_participants where user_id = :id or event_id in (select id from events where owner_id = :id)",
            "delete from event_steps where event_id in (select id from events where owner_id = :id)",
            "delete from events where owner_id = :id",
            "update posts set visibility = 'PRIVATE', group_id = null where group_id in (select id from mentee_groups where owner_id = :id)",
            "delete from mentee_group_members where user_id = :id or group_id in (select id from mentee_groups where owner_id = :id)",
            "delete from mentee_groups where owner_id = :id",
            "delete from connections where user_a_id = :id or user_b_id = :id or requested_by_id = :id",
            "delete from users where id = :id");

    private final EntityManager entityManager;

    @Transactional
    public void delete(Long userId) {
        entityManager.flush();
        entityManager.clear();
        DELETE_STATEMENTS.forEach(sql -> entityManager.createNativeQuery(sql).setParameter(USER_ID, userId).executeUpdate());
    }
}

package com.teamplan.task.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.task.dto.TaskDeleteResponse;
import com.teamplan.task.dto.TaskDetailResponse;
import com.teamplan.task.dto.TaskUpdateRequest;
import com.teamplan.task.service.TaskDetailService;

import lombok.RequiredArgsConstructor;

/**
 * 업무 상세·수정·삭제 API (api-spec E-2~E-4)
 */
@RestController
@RequiredArgsConstructor
public class TaskDetailController {

    private final TaskDetailService taskDetailService;

    /** E-2 업무 상세 → 200 */
    @GetMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> getTask(@PathVariable Long teamId, @PathVariable Long taskId,
                                                      @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(taskDetailService.getDetail(teamId, taskId, loginUserId));
    }

    /** E-3 업무 수정 → 200 */
    @PatchMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> updateTask(@PathVariable Long teamId, @PathVariable Long taskId,
                                                         @RequestBody TaskUpdateRequest request,
                                                         @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK)
                .body(taskDetailService.update(teamId, taskId, loginUserId, request));
    }

    /** E-4 업무 삭제 → 200 */
    @DeleteMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<TaskDeleteResponse> deleteTask(@PathVariable Long teamId, @PathVariable Long taskId,
                                                         @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(taskDetailService.delete(teamId, taskId, loginUserId));
    }
}

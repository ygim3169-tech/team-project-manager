package com.teamplan.task.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.task.dto.TaskCreateRequest;
import com.teamplan.task.dto.TaskCreateResponse;
import com.teamplan.task.service.TaskService;

import lombok.RequiredArgsConstructor;

/**
 * 업무 API
 */
@RestController
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    /** E-1 업무 등록 → 201 */
    @PostMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskCreateResponse> createTask(@PathVariable Long teamId,
                                                         @RequestBody TaskCreateRequest request,
                                                         @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        TaskCreateResponse response = taskService.createTask(teamId, loginUserId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

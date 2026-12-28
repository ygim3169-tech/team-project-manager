package com.teamplan.task.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    /** E-1 업무 등록 → 201 */
    @PostMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskCreateResponse> createTask(@PathVariable Long teamId,
                                                         @RequestBody TaskCreateRequest request) {
        TaskCreateResponse response = taskService.createTask(teamId, devUserId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

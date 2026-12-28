package com.teamplan.task.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 업무 등록 요청 (api-spec E-1 Request Body).
 * 검증(앞뒤 공백 제거, 길이, 과거 마감일)은 api-spec 0-3 순서대로 팀원 확인 뒤에 Service에서 합니다.
 * 그래서 여기에는 @NotBlank 같은 검증 어노테이션을 붙이지 않습니다.
 * offerUserIds(배정 제안)는 이번 단계 범위가 아니라서 받지 않습니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class TaskCreateRequest {

    private String title;
    private String description;
    private LocalDate dueDate;
}

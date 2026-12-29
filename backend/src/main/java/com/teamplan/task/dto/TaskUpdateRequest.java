package com.teamplan.task.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * E-3 업무 수정 요청. 보낸 필드만 바꿉니다.
 * 설명과 마감일은 null을 보내면 지웁니다. 그래서 "보냈는지"를 따로 기록하는 setter를 둡니다.
 */
@Getter
@NoArgsConstructor
public class TaskUpdateRequest {

    private String title;
    private String description;
    private LocalDate dueDate;
    private Integer version;

    private boolean titleSent;
    private boolean descriptionSent;
    private boolean dueDateSent;

    public void setTitle(String title) {
        this.title = title;
        this.titleSent = true;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionSent = true;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
        this.dueDateSent = true;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}

package com.teamplan.activity.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-5 기록의 업무. title은 기록할 때의 제목 사본, 삭제된 업무는 deleted=true(링크 없음)
 */
@Getter
@AllArgsConstructor
public class ActivityTaskRef {

    private Long taskId;
    private String title;
    private boolean deleted;
}

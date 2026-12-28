package com.teamplan.view.dto;

import java.util.List;

import com.teamplan.common.dto.UserRef;
import com.teamplan.task.dto.TaskRow;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ④ 다른 사람 업무 (api-spec D-2 others)
 * totalCount: 필터를 적용한 전체 개수 / filtered: 필터 적용 중 / filterUsers: 고른 사람 / items: 전체 목록(10줄 자르기는 화면이 함)
 */
@Getter
@AllArgsConstructor
public class OthersGroup {

    private int totalCount;
    private boolean filtered;
    private List<UserRef> filterUsers;
    private List<TaskRow> items;
}

package com.teamplan.common.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;

import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.DueLevel;
import com.teamplan.task.entity.TaskStatus;

/**
 * 한국 시간(KST) 기준의 오늘·지금과 마감 표시를 계산합니다(features 0-2).
 * 날짜·시각은 이 클래스로만 얻습니다. 서버 PC의 시간대 설정과 관계없이 KST로 계산합니다.
 */
@Service
public class KstClock {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    /** KST 오늘 날짜 */
    public LocalDate today() {
        return LocalDate.now(KST);
    }

    /** KST 지금 시각(초 단위). 저장할 시각에 씁니다. */
    public LocalDateTime now() {
        return LocalDateTime.now(KST).truncatedTo(ChronoUnit.SECONDS);
    }

    /** 응답의 serverTime처럼 +09:00을 붙여 보낼 시각 */
    public OffsetDateTime nowWithOffset() {
        return OffsetDateTime.now(KST).truncatedTo(ChronoUnit.SECONDS);
    }

    /** 저장한 KST 시각에 +09:00을 붙입니다. */
    public OffsetDateTime toOffset(LocalDateTime kstDateTime) {
        if (kstDateTime == null) {
            return null;
        }
        return kstDateTime.atZone(KST).toOffsetDateTime();
    }

    /**
     * 마감 표시를 계산합니다(api-spec 0-7 Due).
     * 마감일이 없거나 완료된 업무는 표시 없음(NONE)입니다.
     */
    public Due toDue(LocalDate dueDate, TaskStatus status) {
        if (dueDate == null || status == TaskStatus.DONE) {
            return new Due(dueDate, null, DueLevel.NONE);
        }
        long daysLeft = ChronoUnit.DAYS.between(today(), dueDate);
        if (daysLeft < 0) {
            return new Due(dueDate, "지연 " + (-daysLeft) + "일", DueLevel.OVERDUE);
        }
        DueLevel level;
        if (daysLeft <= 1) {
            level = DueLevel.DANGER;
        } else if (daysLeft <= 3) {
            level = DueLevel.WARN;
        } else {
            level = DueLevel.NORMAL;
        }
        return new Due(dueDate, "D-" + daysLeft, level);
    }
}

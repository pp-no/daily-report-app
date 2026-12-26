package com.dailyreport.backend.service;

import com.dailyreport.backend.domain.entity.DailyReport;
import com.dailyreport.backend.domain.entity.User;
import com.dailyreport.backend.domain.repository.DailyReportRepository;
import com.dailyreport.backend.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

/**
 * NotificationService の朝の自動送信の単体テスト。
 * 手動送信と違い、まとめ欄が空のときはメールを送らない。
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final LocalTime TARGET_TIME = LocalTime.of(9, 0);
    private static final LocalDate REPORT_DATE = LocalDate.of(2026, 5, 30);

    @Mock
    private UserRepository userRepository;

    @Mock
    private DailyReportRepository reportRepository;

    @Mock
    private MailService mailService;

    @InjectMocks
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setName("テストユーザー");
        user.setEmail("test@example.com");
        when(userRepository.findByWorkStartTimeAndNotificationEnabled(TARGET_TIME, true))
                .thenReturn(List.of(user));
    }

    @Test
    void sendMorningNotifications_まとめ欄が入力済みの場合_送信される() {
        givenReportWithSummary("昨日のまとめ");

        notificationService.sendMorningNotifications(TARGET_TIME, REPORT_DATE);

        verify(mailService).sendDailyReportSummary(
                "test@example.com", "テストユーザー", REPORT_DATE, "昨日のまとめ");
    }

    @Test
    void sendMorningNotifications_まとめ欄が空白の場合_送信されない() {
        givenReportWithSummary("  ");

        notificationService.sendMorningNotifications(TARGET_TIME, REPORT_DATE);

        verifyNoInteractions(mailService);
    }

    @Test
    void sendMorningNotifications_日報がない場合_送信されない() {
        when(reportRepository.findByUserIdAndReportDate(1L, REPORT_DATE)).thenReturn(Optional.empty());

        notificationService.sendMorningNotifications(TARGET_TIME, REPORT_DATE);

        verifyNoInteractions(mailService);
    }

    private void givenReportWithSummary(String summary) {
        DailyReport report = new DailyReport();
        report.setSummary(summary);
        when(reportRepository.findByUserIdAndReportDate(1L, REPORT_DATE)).thenReturn(Optional.of(report));
    }
}

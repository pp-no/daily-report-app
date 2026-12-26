package com.dailyreport.backend.api.controller;

import com.dailyreport.backend.config.SecurityConfig;
import com.dailyreport.backend.domain.entity.DailyReport;
import com.dailyreport.backend.domain.entity.User;
import com.dailyreport.backend.domain.repository.DailyReportRepository;
import com.dailyreport.backend.domain.repository.UserRepository;
import com.dailyreport.backend.security.JwtFilter;
import com.dailyreport.backend.security.JwtUtil;
import com.dailyreport.backend.service.MailService;
import com.dailyreport.backend.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/notifications/send のテスト。
 *
 * NotificationService は本物を使い、DB とメール送信だけをモックにする。
 * 「どの本文でメールが送られるか」をエンドポイント単位で確認するため。
 */
@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, JwtFilter.class, NotificationService.class})
class NotificationControllerTest {

    private static final String EMAIL = "test@example.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private DailyReportRepository reportRepository;

    @MockitoBean
    private MailService mailService;

    // JwtFilter が依存するビーンをモックに差し替える
    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private final LocalDate yesterday = LocalDate.now(ZoneId.of("Asia/Tokyo")).minusDays(1);

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setName("テストユーザー");
        user.setEmail(EMAIL);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
    }

    @Test
    @WithMockUser(username = EMAIL)
    void send_まとめ欄が入力済みの場合_その内容で送信される() throws Exception {
        givenYesterdayReportWithSummary("昨日のまとめ");

        mockMvc.perform(post("/api/notifications/send"))
                .andExpect(status().isOk())
                .andExpect(content().string("テストメールを送信しました: " + EMAIL));

        verify(mailService).sendDailyReportSummary(EMAIL, "テストユーザー", yesterday, "昨日のまとめ");
    }

    @Test
    @WithMockUser(username = EMAIL)
    void send_まとめ欄が空白の場合_ダミー文で送信される() throws Exception {
        givenYesterdayReportWithSummary("  ");

        mockMvc.perform(post("/api/notifications/send")).andExpect(status().isOk());

        verify(mailService).sendDailyReportSummary(EMAIL, "テストユーザー", yesterday,
                "（サマリーが未入力のため、テスト用のダミーテキストを使用しています）");
    }

    @Test
    @WithMockUser(username = EMAIL)
    void send_まとめ欄がnullの場合_ダミー文で送信される() throws Exception {
        givenYesterdayReportWithSummary(null);

        mockMvc.perform(post("/api/notifications/send")).andExpect(status().isOk());

        verify(mailService).sendDailyReportSummary(EMAIL, "テストユーザー", yesterday,
                "（サマリーが未入力のため、テスト用のダミーテキストを使用しています）");
    }

    @Test
    @WithMockUser(username = EMAIL)
    void send_昨日の日報がない場合_ダミー文で送信される() throws Exception {
        when(reportRepository.findByUserIdAndReportDate(1L, yesterday)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/notifications/send")).andExpect(status().isOk());

        verify(mailService).sendDailyReportSummary(EMAIL, "テストユーザー", yesterday,
                "（昨日の日報が存在しないため、テスト用のダミーテキストを使用しています）");
    }

    @Test
    void send_未認証の場合_401が返りメールは送信されない() throws Exception {
        mockMvc.perform(post("/api/notifications/send"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(mailService);
    }

    private void givenYesterdayReportWithSummary(String summary) {
        DailyReport report = new DailyReport();
        report.setSummary(summary);
        when(reportRepository.findByUserIdAndReportDate(1L, yesterday)).thenReturn(Optional.of(report));
    }
}

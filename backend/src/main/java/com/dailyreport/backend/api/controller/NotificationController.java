package com.dailyreport.backend.api.controller;

import com.dailyreport.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 通知コントローラー
 *
 * 【役割】プロフィール画面の「今すぐ送信」ボタンに対応するエンドポイントを提供する。
 * スケジューラーは毎日自動で動くが、このエンドポイントは任意のタイミングで
 * 手動でメール送信を確認したいときに使う。
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * POST /api/notifications/send（即時メール送信）
     *
     * ログイン中のユーザーに対して昨日の日報サマリーを今すぐ送信する。
     * 昨日の日報が存在しない、またはサマリーが未入力の場合はダミーテキストで送信する。
     * これにより日報の有無に関わらず動作確認ができる。
     */
    @PostMapping("/send")
    public ResponseEntity<String> sendTestNotification(
            @AuthenticationPrincipal UserDetails userDetails) {

        String email = userDetails.getUsername();
        notificationService.sendTestNotification(email);
        return ResponseEntity.ok("テストメールを送信しました: " + email);
    }
}

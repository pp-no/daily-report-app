package com.dailyreport.backend.api.controller;

import com.dailyreport.backend.api.dto.ChangePasswordRequest;
import com.dailyreport.backend.api.dto.UserRequest;
import com.dailyreport.backend.api.dto.UserResponse;
import com.dailyreport.backend.security.JwtUtil;
import com.dailyreport.backend.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

/**
 * ユーザーコントローラー
 *
 * 【役割】プロフィール取得・更新のエンドポイントを提供する。
 * /me というパスは「ログイン中の自分」を指す REST の慣習的な表現。
 * URL に ID を含めないことで、他人のプロフィールを操作できない構造になっている。
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final JwtUtil jwtUtil;

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    /**
     * GET /api/users/me（自分のプロフィール取得）
     * JWT から取得したメールアドレスを使って自分の情報を返す。
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getProfile(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(userService.getProfile(userDetails.getUsername()));
    }

    /**
     * PUT /api/users/me（プロフィール更新）
     * 名前・メールアドレス・業務開始時刻・通知設定を一括更新する。
     */
    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @RequestBody @Valid UserRequest request,
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletResponse response) {
        UserResponse updated = userService.updateProfile(request, userDetails.getUsername());
        // メールアドレスが変わった場合、新しいJWTをCookieに上書きして認証を維持する
        if (!request.email().equals(userDetails.getUsername())) {
            String newToken = jwtUtil.generateToken(request.email());
            ResponseCookie cookie = ResponseCookie.from("token", newToken)
                    .httpOnly(true)
                    .secure(cookieSecure)
                    .path("/")
                    .sameSite("Strict")
                    .maxAge(7 * 24 * 60 * 60)
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        return ResponseEntity.ok(updated);
    }

    /**
     * PUT /api/users/me/password（パスワード変更）
     * 現在のパスワードを照合してから新しいパスワードに変更する。
     * 成功時は 204 No Content を返す（レスポンスボディなし）。
     */
    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @RequestBody @Valid ChangePasswordRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        userService.changePassword(request, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}

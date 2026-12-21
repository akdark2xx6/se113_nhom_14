package com.realestates.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.realestates.backend.auth.application.AuthBrowserSessionLifecyclePort;
import com.realestates.backend.auth.application.SupabaseAuthPort;
import com.realestates.backend.auth.application.SupabaseAuthenticatedSession;
import com.realestates.backend.auth.application.SupabaseVerifiedIdentity;
import com.realestates.backend.auth.domain.PhienXacThuc;
import com.realestates.backend.auth.domain.PhienXacThucRepository;
import com.realestates.backend.auth.domain.TaiKhoan;
import com.realestates.backend.auth.domain.TaiKhoanRepository;
import com.realestates.backend.auth.domain.TrangThaiTaiKhoan;
import com.realestates.backend.auth.domain.VaiTroTaiKhoan;
import com.realestates.backend.auth.infrastructure.PostgreSqlPhienXacThucRepository;
import com.realestates.backend.config.AuthSessionCookieConfig;
import com.realestates.backend.database.TestDatabaseSettings;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * ST-DF-10: sau khi đặt lại mật khẩu trên PostgreSQL, mọi phiên cũ bị thu hồi.
 * Cookie cũ phải nhận 401 CHUA_DANG_NHAP (không phải 503) và trình duyệt còn cookie cũ
 * vẫn đăng nhập lại được. Supabase Auth được giả lập; tài khoản và phiên nằm trong PostgreSQL.
 */
@SpringBootTest(properties = {"app.repository.type=postgres", "app.security.allowed-origins=https://localhost"})
@AutoConfigureMockMvc
@ContextConfiguration(initializers = TestDatabaseSettings.SpringInitializer.class)
class PostgreSqlThuHoiPhienSauDatLaiMatKhauTests {

    @Autowired private MockMvc mvc;
    @Autowired private TaiKhoanRepository taiKhoanRepository;
    @Autowired private PhienXacThucRepository phienRepository;
    @Autowired private AuthBrowserSessionLifecyclePort phienTrinhDuyet;
    @MockitoBean private SupabaseAuthPort supabaseAuth;

    @Test
    @DisplayName("Cookie cũ sau khi đặt lại mật khẩu trả 401 CHUA_DANG_NHAP trên PostgreSQL")
    void cookieCuSauDatLaiMatKhau() throws Exception {
        assertThat(phienRepository).isInstanceOf(PostgreSqlPhienXacThucRepository.class);
        TaiKhoan tk = taoTaiKhoan();
        String cookieCu = themPhien(tk);
        goi(cookieCu).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(tk.getEmail()));

        datLaiMatKhau(tk);

        goi(cookieCu).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.maLoi").value("CHUA_DANG_NHAP"));
    }

    @Test
    @DisplayName("Trình duyệt còn cookie cũ vẫn đăng nhập lại được bằng mật khẩu mới")
    void dangNhapLaiKhiConCookieCu() throws Exception {
        TaiKhoan tk = taoTaiKhoan();
        String cookieCu = themPhien(tk);
        datLaiMatKhau(tk);
        when(supabaseAuth.authenticateWithPassword(anyString(), anyString())).thenAnswer(goiLai -> new SupabaseAuthenticatedSession(
                tk.getSupabaseAuthUserId(), tk.getEmail(), true, UUID.randomUUID(), "access-moi", "refresh-moi",
                Instant.now().plusSeconds(3600), null, null));

        String noiDung = "{\"email\":\"" + tk.getEmail() + "\",\"matKhau\":\"MatKhauMoi123456!\"}";
        // Đối chứng: cùng yêu cầu, không kèm cookie cũ
        guiCongKhai("/api/auth/login", noiDung, null).andExpect(status().isOk());
        guiCongKhai("/api/auth/login", noiDung, cookieCu).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Thu hồi hàng loạt xóa token nhưng vẫn đọc lại được phiên từ PostgreSQL")
    void thuHoiHangLoatXoaTokenVaDocLaiDuoc() {
        TaiKhoan tk = taoTaiKhoan();
        themPhien(tk);
        themPhien(tk);

        int soPhien = phienRepository.revokeAllByTaiKhoanId(tk.getId(), PhienXacThuc.LY_DO_DAT_LAI_MAT_KHAU, Instant.now());

        assertThat(soPhien).isEqualTo(2);
        assertThat(phienRepository.findByTaiKhoanId(tk.getId())).hasSize(2).allSatisfy(phien -> {
            assertThat(phien.isDaThuHoi()).isTrue();
            assertThat(phien.getLyDoThuHoi()).isEqualTo(PhienXacThuc.LY_DO_DAT_LAI_MAT_KHAU);
            assertThat(phien.getAccessTokenMaHoa()).isNull();
            assertThat(phien.getSupabaseSessionId()).isNotNull();
        });
    }

    private TaiKhoan taoTaiKhoan() {
        Instant luc = Instant.now();
        UUID id = UUID.randomUUID();
        return taiKhoanRepository.save(TaiKhoan.khoiPhucTuLuuTru(id, UUID.randomUUID(),
                "st-df-10-" + id + "@example.test", "Người thử", "0901234567", VaiTroTaiKhoan.NGUOI_DUNG,
                TrangThaiTaiKhoan.HOAT_DONG, true, 0L, "san_sang", null, luc, luc, luc));
    }

    private void datLaiMatKhau(TaiKhoan tk) throws Exception {
        when(supabaseAuth.verifyPasswordRecoveryTokenHash(anyString())).thenReturn(new SupabaseVerifiedIdentity(
                tk.getSupabaseAuthUserId(), tk.getEmail(), true, "Người thử", "0901234567"));
        guiCongKhai("/api/auth/password/reset",
                "{\"tokenHash\":\"st-df-10-token\",\"matKhauMoi\":\"MatKhauMoi123456!\"}", null)
                .andExpect(status().isOk());
    }

    private ResultActions guiCongKhai(String duongDan, String noiDung, String cookiePhien) throws Exception {
        String csrf = phienTrinhDuyet.issueAnonymousCsrfToken();
        var yeuCau = post(duongDan).secure(true)
                .header(HttpHeaders.ORIGIN, "https://localhost")
                .header(AuthSessionCookieConfig.CSRF_HEADER_NAME, csrf)
                .cookie(new Cookie(AuthSessionCookieConfig.CSRF_COOKIE_NAME, csrf))
                .contentType(MediaType.APPLICATION_JSON).content(noiDung);
        if (cookiePhien != null) {
            yeuCau.cookie(new Cookie(AuthSessionCookieConfig.SESSION_COOKIE_NAME, cookiePhien));
        }
        return mvc.perform(yeuCau);
    }

    private ResultActions goi(String cookie) throws Exception {
        return mvc.perform(get("/api/me").secure(true)
                .cookie(new Cookie(AuthSessionCookieConfig.SESSION_COOKIE_NAME, cookie)));
    }

    private String themPhien(TaiKhoan tk) {
        String cookie = "st-df-10-" + UUID.randomUUID();
        phienRepository.save(new PhienXacThuc(UUID.randomUUID(), tk.getId(), phienTrinhDuyet.hashSessionCookie(cookie),
                tk.getMocThuHoi(), Instant.now(), null, null, UUID.randomUUID(),
                "access".getBytes(StandardCharsets.UTF_8), "refresh".getBytes(StandardCharsets.UTF_8),
                Instant.now().plusSeconds(3600), "v1", 0L, null, null, false));
        return cookie;
    }
}

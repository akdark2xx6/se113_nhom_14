package com.realestates.backend.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.realestates.backend.auth.application.AuthRegistrationService;
import com.realestates.backend.auth.application.SupabaseAuthPort;
import com.realestates.backend.auth.application.SupabaseRegisteredUser;
import com.realestates.backend.auth.domain.TaiKhoan;
import com.realestates.backend.auth.exception.AuthValidationException;
import com.realestates.backend.auth.exception.EmailAlreadyExistsException;
import com.realestates.backend.auth.infrastructure.InMemoryTaiKhoanRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Lab 1 SE113 - Nhóm 14. Ca VAL-01: phân vùng tương đương cho email đăng ký, viết ngày 21/12/2026. */
class Lab1EmailDangKyTest {

    private final List<String> emailDaGuiXacMinh = new ArrayList<>();
    private final InMemoryTaiKhoanRepository taiKhoan = new InMemoryTaiKhoanRepository();
    private final AuthRegistrationService dichVu = new AuthRegistrationService(taiKhoan, new SupabaseAuthPort() {
        @Override
        public SupabaseRegisteredUser registerUser(String email, String matKhau, String hoTen, String soDienThoai) {
            return new SupabaseRegisteredUser(UUID.randomUUID(), email, false);
        }

        @Override
        public void sendSignupVerificationEmail(String email) {
            emailDaGuiXacMinh.add(email);
        }
    });

    private void dangKy(String email) {
        dichVu.dangKyNguoiDung(Map.of("email", email, "matKhau", "MatKhauAnToan123!", "hoTen", "Nguyễn Văn A"));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "   ", "khoa.uit.edu.vn", "khoa@", "@uit.edu.vn", "khoa@uit", "kho a@uit.edu.vn"})
    @DisplayName("VAL-01 V1, V2: email rỗng hoặc sai định dạng bị từ chối, không tạo tài khoản")
    void emailSaiBiTuChoi(String email) {
        assertThatThrownBy(() -> dangKy(email)).isInstanceOfSatisfying(AuthValidationException.class,
                loi -> assertThat(loi.getTruongLoi()).singleElement()
                        .satisfies(truong -> assertThat(truong.truong()).isEqualTo("email")));
        assertThat(emailDaGuiXacMinh).isEmpty();
    }

    @Test
    @DisplayName("VAL-01 V3: email đã tồn tại bị từ chối, kể cả khác chữ hoa")
    void emailTrungBiTuChoi() {
        dangKy("user1@example.com");
        assertThatThrownBy(() -> dangKy("User1@Example.com")).isInstanceOf(EmailAlreadyExistsException.class);
        assertThat(emailDaGuiXacMinh).containsExactly("user1@example.com");
    }

    @Test
    @DisplayName("VAL-01 V4: email hợp lệ tạo tài khoản chưa xác minh và gửi liên kết xác minh")
    void emailHopLe() {
        dangKy("sinhvien.ktpm2024@uit.edu.vn");
        TaiKhoan moi = taiKhoan.findByEmail("sinhvien.ktpm2024@uit.edu.vn").orElseThrow();
        assertThat(moi.isEmailDaXacMinh()).isFalse();
        assertThat(emailDaGuiXacMinh).containsExactly("sinhvien.ktpm2024@uit.edu.vn");
    }
}

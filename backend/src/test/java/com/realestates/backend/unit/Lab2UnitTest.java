package com.realestates.backend.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.realestates.backend.auth.domain.PhienXacThuc;
import com.realestates.backend.auth.domain.TaiKhoan;
import com.realestates.backend.auth.domain.TrangThaiTaiKhoan;
import com.realestates.backend.auth.domain.VaiTroTaiKhoan;
import com.realestates.backend.domain.model.PriceConverter;
import com.realestates.backend.domain.model.PriceConverter.DonViGia;
import com.realestates.backend.listing.domain.HanMucThangHelper;
import com.realestates.backend.listing.domain.KiemTraNoiDungTin;
import com.realestates.backend.listing.domain.KiemTraSoLuongAnh;
import com.realestates.backend.listing.domain.LoiTruongNoiDung;
import com.realestates.backend.listing.domain.QuyTacQuanLyTin;
import com.realestates.backend.wallet.domain.GoiDayTin;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lab 2 SE113 - Nhóm 14. Mỗi phương thức utcidNN ứng với đúng một dòng UTCIDNN của sheet FunctionN
 * trong Lab2_SE113.xlsx. Chép vào backend/src/test/java/com/realestates/backend/unit rồi chạy:
 * mvnw test -Dtest=Lab2UnitTest
 */
@DisplayName("Lab 2 - Unit test")
class Lab2UnitTest {

    @Nested
    @DisplayName("Function1 PriceConverter.quyDoi")
    class Function1 {

        private void dung(String gia, DonViGia donVi, String dienTich, String tong, String m2) {
            var kq = PriceConverter.quyDoi(new BigDecimal(gia), donVi, new BigDecimal(dienTich));
            assertThat(kq.giaTongChuanVnd()).isEqualTo(new BigDecimal(tong));
            assertThat(kq.giaM2ChuanVnd()).isEqualTo(new BigDecimal(m2));
        }

        private void sai(BigDecimal gia, DonViGia donVi, BigDecimal dienTich, String thongDiep) {
            assertThatThrownBy(() -> PriceConverter.quyDoi(gia, donVi, dienTich))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(thongDiep);
        }

        @Test void utcid01() { dung("2000000000", DonViGia.TONG_VND, "100", "2000000000.00", "20000000.00"); }
        @Test void utcid02() { dung("20000000", DonViGia.VND_M2, "100", "2000000000.00", "20000000.00"); }
        @Test void utcid03() { dung("1000000", DonViGia.VND_NGAY, "100", "30000000.00", "300000.00"); }
        @Test void utcid04() { dung("30000000", DonViGia.VND_THANG, "100", "30000000.00", "300000.00"); }
        @Test void utcid05() { dung("360000000", DonViGia.VND_NAM, "100", "30000000.00", "300000.00"); }
        @Test void utcid06() { dung("10000", DonViGia.VND_M2_NGAY, "100", "30000000.00", "300000.00"); }
        @Test void utcid07() { dung("300000", DonViGia.VND_M2_THANG, "100", "30000000.00", "300000.00"); }
        @Test void utcid08() { dung("1000000", DonViGia.VND_NAM, "3", "83333.33", "27777.78"); }
        @Test void utcid09() { dung("100000000", DonViGia.TONG_VND, "3", "100000000.00", "33333333.33"); }
        @Test void utcid10() { dung("1", DonViGia.TONG_VND, "8", "1.00", "0.13"); }
        @Test void utcid11() { dung("0.01", DonViGia.VND_THANG, "1", "0.01", "0.01"); }

        @Test void utcid12() {
            sai(BigDecimal.ZERO, DonViGia.TONG_VND, BigDecimal.TEN, "Giá gốc phải lớn hơn 0");
            sai(new BigDecimal("-1"), DonViGia.TONG_VND, BigDecimal.TEN, "Giá gốc phải lớn hơn 0");
        }

        @Test void utcid13() {
            sai(BigDecimal.TEN, DonViGia.TONG_VND, BigDecimal.ZERO, "Diện tích phải lớn hơn 0");
            sai(BigDecimal.TEN, DonViGia.TONG_VND, new BigDecimal("-5"), "Diện tích phải lớn hơn 0");
        }

        @Test void utcid14() {
            sai(null, DonViGia.TONG_VND, BigDecimal.TEN, "Giá gốc phải lớn hơn 0");
            sai(BigDecimal.TEN, null, BigDecimal.TEN, "Đơn vị giá không được để trống");
            sai(BigDecimal.TEN, DonViGia.TONG_VND, null, "Diện tích phải lớn hơn 0");
        }
    }

    @Nested
    @DisplayName("Function2 QuyTacQuanLyTin")
    class Function2 {

        private final UUID v1 = UUID.fromString("00000000-0000-4000-8000-000000000001");
        private final UUID v2 = UUID.fromString("00000000-0000-4000-8000-000000000002");

        @Test void utcid01() { assertThat(QuyTacQuanLyTin.choPhepSua("da_duyet")).isTrue(); }
        @Test void utcid02() { assertThat(QuyTacQuanLyTin.choPhepSua("bi_tu_choi")).isTrue(); }
        @Test void utcid03() { assertThat(QuyTacQuanLyTin.choPhepSua("cho_kiem_duyet")).isFalse(); }

        @Test void utcid04() {
            assertThat(QuyTacQuanLyTin.choPhepSua("da_xoa")).isFalse();
            assertThat(QuyTacQuanLyTin.choPhepSua("bi_go_vi_pham")).isFalse();
        }

        @Test void utcid05() { assertThat(QuyTacQuanLyTin.choPhepSua(null)).isFalse(); }

        @Test void utcid06() {
            assertThat(QuyTacQuanLyTin.choPhepXoa("cho_kiem_duyet")).isTrue();
            assertThat(QuyTacQuanLyTin.choPhepXoa("da_duyet")).isTrue();
            assertThat(QuyTacQuanLyTin.choPhepXoa("bi_tu_choi")).isTrue();
        }

        @Test void utcid07() {
            assertThat(QuyTacQuanLyTin.choPhepXoa("da_xoa")).isFalse();
            assertThat(QuyTacQuanLyTin.choPhepXoa("bi_go_vi_pham")).isFalse();
        }

        @Test void utcid08() { assertThat(QuyTacQuanLyTin.choPhepXoa(null)).isFalse(); }
        @Test void utcid09() { assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, v1, v1)).isTrue(); }

        @Test void utcid10() {
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 1, v1, v1)).isFalse();
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 3, v1, v1)).isFalse();
        }

        @Test void utcid11() { assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, v1, v2)).isFalse(); }

        @Test void utcid12() {
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, null, v1)).isFalse();
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, v1, null)).isFalse();
        }
    }

    @Nested
    @DisplayName("Function3 KiemTraNoiDungTin.kiemTra")
    class Function3 {

        private Map<String, Object> tin(Object... thayDoi) {
            Map<String, Object> du = new HashMap<>(Map.ofEntries(
                    Map.entry("tieuDe", "Căn hộ 2 phòng ngủ"),
                    Map.entry("moTa", "Nhà mới, đủ nội thất"),
                    Map.entry("loaiGiaoDich", "ban"),
                    Map.entry("loaiBds", "can_ho"),
                    Map.entry("giaGoc", "2000000000"),
                    Map.entry("donViGia", "vnd_tong"),
                    Map.entry("dienTichM2", "100"),
                    Map.entry("diaChi", "1 Võ Văn Ngân"),
                    Map.entry("khuVuc", "Thủ Đức, TP.HCM"),
                    Map.entry("viDo", "10.87"),
                    Map.entry("kinhDo", "106.803")));
            for (int i = 0; i < thayDoi.length; i += 2) {
                du.put((String) thayDoi[i], thayDoi[i + 1]);
            }
            return du;
        }

        private void hopLe(Map<String, Object> du) {
            var kq = KiemTraNoiDungTin.kiemTra(du);
            assertThat(kq.loi()).isEmpty();
            assertThat(kq.hopLe()).isTrue();
            assertThat(kq.noiDung()).isNotNull();
        }

        private void loi(Map<String, Object> du, String... truong) {
            var kq = KiemTraNoiDungTin.kiemTra(du);
            assertThat(kq.hopLe()).isFalse();
            assertThat(kq.noiDung()).isNull();
            assertThat(kq.loi()).extracting(LoiTruongNoiDung::truong).containsExactlyInAnyOrder(truong);
        }

        @Test void utcid01() { hopLe(tin()); }

        @Test void utcid02() {
            hopLe(tin("loaiGiaoDich", "cho_thue", "donViGia", "vnd_thang", "giaGoc", "15000000"));
        }

        @Test void utcid03() {
            hopLe(tin("viDo", "90", "kinhDo", "-180"));
            hopLe(tin("viDo", "-90", "kinhDo", "180"));
        }

        @Test void utcid04() { hopLe(tin("giaGoc", "0.01", "dienTichM2", "0.01")); }

        @Test void utcid05() {
            loi(tin("tieuDe", null), "tieuDe");
            loi(tin("tieuDe", ""), "tieuDe");
            loi(tin("tieuDe", "   "), "tieuDe");
        }

        @Test void utcid06() { loi(tin("moTa", "", "khuVuc", " ", "diaChi", null), "moTa", "khuVuc", "diaChi"); }

        @Test void utcid07() {
            loi(tin("giaGoc", "0"), "giaGoc");
            loi(tin("giaGoc", "-500000"), "giaGoc");
        }

        @Test void utcid08() {
            loi(tin("dienTichM2", "0"), "dienTichM2");
            loi(tin("dienTichM2", "-25.5"), "dienTichM2");
        }

        @Test void utcid09() {
            loi(tin("loaiBds", "biet_thu_bien"), "loaiBds");
            loi(tin("loaiGiaoDich", "thue"), "loaiGiaoDich");
        }

        @Test void utcid10() {
            loi(tin("donViGia", "vnd_thang"), "donViGia");
            loi(tin("donViGia", "usd"), "donViGia");
        }

        @Test void utcid11() {
            loi(tin("viDo", "90.0001"), "viDo");
            loi(tin("viDo", "-90.0001"), "viDo");
            loi(tin("kinhDo", "180.0001"), "kinhDo");
            loi(tin("kinhDo", "-180.0001"), "kinhDo");
        }

        @Test void utcid12() {
            loi(tin("giaGoc", "abc"), "giaGoc");
            loi(tin("giaGoc", "1e9"), "giaGoc");
            loi(tin("giaGoc", 2000000000), "giaGoc");
            loi(tin("viDo", "abc"), "viDo");
        }

        @Test void utcid13() { loi(tin("maliciousField", "x"), "maliciousField"); }

        @Test void utcid14() {
            loi(null, "tieuDe", "moTa", "loaiGiaoDich", "loaiBds", "giaGoc", "donViGia", "dienTichM2",
                    "diaChi", "khuVuc", "viDo", "kinhDo");
        }
    }

    @Nested
    @DisplayName("Function4 KiemTraSoLuongAnh.kiemTra")
    class Function4 {

        private List<Object> anh(int soLuong) {
            return new ArrayList<>(IntStream.rangeClosed(1, soLuong)
                    .mapToObj(i -> String.format("00000000-0000-4000-8000-%012x", i)).toList());
        }

        private void hopLe(int soLuong) {
            var kq = KiemTraSoLuongAnh.kiemTra(anh(soLuong));
            assertThat(kq.hopLe()).isTrue();
            assertThat(kq.anhIds()).extracting(UUID::toString).containsExactlyElementsOf(
                    anh(soLuong).stream().map(Object::toString).toList());
        }

        private void loi(Object anhIds, String thongDiep) {
            var kq = KiemTraSoLuongAnh.kiemTra(anhIds);
            assertThat(kq.hopLe()).isFalse();
            assertThat(kq.anhIds()).isNull();
            assertThat(kq.loi()).isEqualTo(new LoiTruongNoiDung("anhIds", thongDiep));
        }

        @Test void utcid01() { hopLe(6); }
        @Test void utcid02() { hopLe(1); }
        @Test void utcid03() { hopLe(12); }
        @Test void utcid04() { loi(anh(0), "Số ảnh phải từ 1 đến 12."); }
        @Test void utcid05() { loi(anh(13), "Số ảnh phải từ 1 đến 12."); }
        @Test void utcid06() { loi(null, "Trường bắt buộc, không được thiếu hoặc null."); }
        @Test void utcid07() { loi("khong-phai-mang", "Trường phải là mảng mã ảnh."); }

        @Test void utcid08() {
            loi(List.of("khong-phai-uuid"), "Mỗi phần tử phải là mã ảnh dạng UUID.");
            loi(List.of(123), "Mỗi phần tử phải là mã ảnh dạng UUID.");
        }

        @Test void utcid09() {
            Object a = anh(1).getFirst();
            loi(List.of(a, a), "Không được lặp lại cùng một ảnh.");
        }

        @Test void utcid10() {
            String a = "abcdefab-cdef-4abc-8def-abcdefabcdef";
            loi(List.of(a, a.toUpperCase()), "Không được lặp lại cùng một ảnh.");
        }
    }

    @Nested
    @DisplayName("Function5 PhienXacThuc.conHieuLuc")
    class Function5 {

        private static final Instant T0 = Instant.parse("2026-11-24T05:00:00Z");
        private final UUID chu = UUID.fromString("00000000-0000-4000-8000-00000000000a");

        private TaiKhoan taiKhoan(long mocThuHoi, TrangThaiTaiKhoan trangThai, boolean emailDaXacMinh, String dongBo) {
            return TaiKhoan.khoiPhucTuLuuTru(chu, UUID.randomUUID(), "u1@example.com", "U1", null,
                    VaiTroTaiKhoan.NGUOI_DUNG, trangThai, emailDaXacMinh, mocThuHoi, dongBo,
                    "san_sang".equals(dongBo) ? null : UUID.randomUUID(), T0, T0, T0);
        }

        private TaiKhoan hoatDong(long mocThuHoi) {
            return taiKhoan(mocThuHoi, TrangThaiTaiKhoan.HOAT_DONG, true, "san_sang");
        }

        private PhienXacThuc phien(UUID taiKhoanId, long mocLucCap) {
            return PhienXacThuc.taoPhienMoi(UUID.randomUUID(), taiKhoanId, "a".repeat(64), mocLucCap, T0,
                    UUID.randomUUID(), new byte[] {1}, new byte[] {2}, T0.plusSeconds(3600), "v1");
        }

        @Test void utcid01() { assertThat(phien(chu, 1).conHieuLuc(hoatDong(1))).isTrue(); }
        @Test void utcid02() { assertThat(phien(chu, 0).conHieuLuc(hoatDong(0))).isTrue(); }

        @Test void utcid03() {
            assertThat(phien(chu, 1).thuHoi(PhienXacThuc.LY_DO_DANG_XUAT, T0).conHieuLuc(hoatDong(1))).isFalse();
        }

        @Test void utcid04() { assertThat(phien(chu, 1).conHieuLuc(hoatDong(2))).isFalse(); }

        @Test void utcid05() {
            assertThat(phien(chu, 1).conHieuLuc(taiKhoan(1, TrangThaiTaiKhoan.BI_KHOA, true, "san_sang"))).isFalse();
        }

        @Test void utcid06() {
            TaiKhoan moKhoa = taiKhoan(1, TrangThaiTaiKhoan.BI_KHOA, true, "san_sang")
                    .tangMocThuHoi("san_sang", T0).capNhatTrangThai(TrangThaiTaiKhoan.HOAT_DONG, T0);
            assertThat(moKhoa.getMocThuHoi()).isEqualTo(2);
            assertThat(phien(chu, 1).conHieuLuc(moKhoa)).isFalse();
        }

        @Test void utcid07() { assertThat(phien(chu, 2).conHieuLuc(hoatDong(2))).isTrue(); }

        @Test void utcid08() {
            assertThat(phien(chu, 1).conHieuLuc(null)).isFalse();
            assertThat(phien(UUID.randomUUID(), 1).conHieuLuc(hoatDong(1))).isFalse();
        }

        @Test void utcid09() {
            assertThat(phien(chu, 1).conHieuLuc(taiKhoan(1, TrangThaiTaiKhoan.HOAT_DONG, false, "san_sang"))).isFalse();
            assertThat(phien(chu, 1).conHieuLuc(taiKhoan(1, TrangThaiTaiKhoan.HOAT_DONG, true, "dang_dat_lai"))).isFalse();
        }

        @Test void utcid10() { assertThat(phien(chu, 3).conHieuLuc(hoatDong(2))).isFalse(); }
    }

    @Nested
    @DisplayName("Function6 HanMucThangHelper & GoiDayTin")
    class Function6 {

        private static final Instant H = Instant.parse("2026-12-01T00:00:00Z");

        private void thang(String thoiDiemUtc, String dauThang) {
            assertThat(HanMucThangHelper.dauThangVietNam(Instant.parse(thoiDiemUtc))).isEqualTo(LocalDate.parse(dauThang));
        }

        private void goi(String trangThai, Instant hetHanLuc, Instant now, boolean dangHieuLuc, boolean hetHanThucTe) {
            var goi = new GoiDayTin(UUID.randomUUID(), UUID.randomUUID(), trangThai, Duration.ofDays(5), hetHanLuc);
            assertThat(goi.laDangHieuLuc(now)).isEqualTo(dangHieuLuc);
            assertThat(goi.laHetHanThucTe(now)).isEqualTo(hetHanThucTe);
        }

        @Test void utcid01() { thang("2026-11-15T05:00:00Z", "2026-11-01"); }
        @Test void utcid02() { thang("2026-11-30T16:59:59Z", "2026-11-01"); }
        @Test void utcid03() { thang("2026-11-30T17:00:00Z", "2026-12-01"); }
        @Test void utcid04() { thang("2026-12-31T17:00:00Z", "2027-01-01"); }
        @Test void utcid05() { goi("dang_hoat_dong", H, H.minus(Duration.ofDays(5)), true, false); }
        @Test void utcid06() { goi("dang_hoat_dong", H, H.minusMillis(1), true, false); }
        @Test void utcid07() { goi("dang_hoat_dong", H, H, false, true); }
        @Test void utcid08() { goi("dang_hoat_dong", H, H.plusSeconds(1), false, true); }
        @Test void utcid09() { goi("tam_dung_cho_duyet", null, H, true, false); }

        @Test void utcid10() {
            goi("het_han", H, H.minusSeconds(1), false, false);
            goi("ket_thuc_do_go_tin", H, H.minusSeconds(1), false, false);
        }

        @Test void utcid11() { goi("dang_hoat_dong", null, H, false, false); }

        @Test void utcid12() {
            assertThatThrownBy(() -> new GoiDayTin(UUID.randomUUID(), UUID.randomUUID(), null, Duration.ZERO, H))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage("trangThai không được null");
        }
    }
}

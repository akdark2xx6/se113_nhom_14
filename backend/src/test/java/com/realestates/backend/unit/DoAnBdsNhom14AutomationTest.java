package com.realestates.backend.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.realestates.backend.domain.model.PriceConverter;
import com.realestates.backend.domain.model.PriceConverter.DonViGia;
import com.realestates.backend.listing.domain.HanMucThangHelper;
import com.realestates.backend.listing.domain.KiemTraAnh;
import com.realestates.backend.listing.domain.KiemTraNoiDungTin;
import com.realestates.backend.listing.domain.KiemTraSoLuongAnh;
import com.realestates.backend.listing.domain.LoaiBds;
import com.realestates.backend.listing.domain.LoaiGiaoDich;
import com.realestates.backend.listing.domain.LoiTruongNoiDung;
import com.realestates.backend.listing.domain.QuyTacQuanLyTin;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Lab 3 - Kiểm thử tự động, SE113.R11, Nhóm 14.
 * Bản viết lại ngày 21/12/2026 theo Ma trận Test Case (35 ca), vì tệp gốc không còn.
 * Mỗi phương thức ứng với một mã ca, ghi ở @DisplayName.
 * Chạy: .\mvnw.cmd test -Dtest=DoAnBdsNhom14AutomationTest
 */
@DisplayName("Lab 3 - Kiểm thử tự động")
class DoAnBdsNhom14AutomationTest {

    @Nested
    @DisplayName("PriceConverter")
    class QuyDoiGia {

        private void kiemTra(String gia, DonViGia donVi, String dienTich, String tong, String giaM2) {
            var ketQua = PriceConverter.quyDoi(new BigDecimal(gia), donVi, new BigDecimal(dienTich));
            assertThat(ketQua.giaTongChuanVnd()).isEqualByComparingTo(tong);
            assertThat(ketQua.giaM2ChuanVnd()).isEqualByComparingTo(giaM2);
        }

        @Test
        @DisplayName("TC_PC_01: bán theo tổng giá")
        void testQuyDoiBanTongVnd() {
            kiemTra("6000000000", DonViGia.TONG_VND, "100", "6000000000", "60000000");
        }

        @Test
        @DisplayName("TC_PC_02: bán theo m2")
        void testQuyDoiBanVndM2() {
            kiemTra("50000000", DonViGia.VND_M2, "80", "4000000000", "50000000");
        }

        @Test
        @DisplayName("TC_PC_03: thuê theo tháng")
        void testQuyDoiThueVndThang() {
            kiemTra("15000000", DonViGia.VND_THANG, "50", "15000000", "300000");
        }

        @Test
        @DisplayName("TC_PC_04: thuê theo ngày, nhân 30")
        void testQuyDoiThueVndNgay() {
            kiemTra("500000", DonViGia.VND_NGAY, "50", "15000000", "300000");
        }

        @Test
        @DisplayName("TC_PC_05: thuê theo năm, chia 12")
        void testQuyDoiThueVndNam() {
            kiemTra("120000000", DonViGia.VND_NAM, "50", "10000000", "200000");
        }

        @Test
        @DisplayName("TC_PC_06: thuê theo m2 mỗi ngày")
        void testQuyDoiThueVndM2Ngay() {
            kiemTra("10000", DonViGia.VND_M2_NGAY, "100", "30000000", "300000");
        }

        @Test
        @DisplayName("TC_PC_07: thuê theo m2 mỗi tháng")
        void testQuyDoiThueVndM2Thang() {
            kiemTra("250000", DonViGia.VND_M2_THANG, "80", "20000000", "250000");
        }

        @Test
        @DisplayName("TC_PC_08: làm tròn HALF_UP hai chữ số")
        void testLamTronHalfUp() {
            kiemTra("4999999999", DonViGia.TONG_VND, "100", "4999999999", "49999999.99");
            // 1 / 8 = 0,125 nằm đúng giữa hai mức, HALF_UP phải làm tròn lên 0,13.
            kiemTra("1", DonViGia.TONG_VND, "8", "1", "0.13");
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-1", "-0.01"})
        @DisplayName("TC_PC_09: giá không dương bị từ chối")
        void testGiaGocKhongHopLe(String gia) {
            assertThatThrownBy(() -> PriceConverter.quyDoi(new BigDecimal(gia), DonViGia.TONG_VND, BigDecimal.TEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Giá gốc phải lớn hơn 0");
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "-5", "-0.01"})
        @DisplayName("TC_PC_10: diện tích không dương bị từ chối")
        void testDienTichKhongHopLe(String dienTich) {
            assertThatThrownBy(() -> PriceConverter.quyDoi(BigDecimal.TEN, DonViGia.TONG_VND, new BigDecimal(dienTich)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Diện tích phải lớn hơn 0");
        }

        @Test
        @DisplayName("TC_PC_11: tham số null bị từ chối")
        void testThamSoNull() {
            assertThatThrownBy(() -> PriceConverter.quyDoi(null, DonViGia.TONG_VND, BigDecimal.TEN))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> PriceConverter.quyDoi(BigDecimal.TEN, null, BigDecimal.TEN))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> PriceConverter.quyDoi(BigDecimal.TEN, DonViGia.TONG_VND, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("KiemTraNoiDungTin")
    class NoiDungTin {

        private Map<String, Object> tinBan() {
            Map<String, Object> tin = new HashMap<>();
            tin.put("tieuDe", "Căn hộ hai phòng ngủ");
            tin.put("moTa", "Căn hộ tầng trung, nội thất cơ bản");
            tin.put("loaiGiaoDich", "ban");
            tin.put("loaiBds", "can_ho");
            tin.put("giaGoc", "2000000000");
            tin.put("donViGia", "vnd_tong");
            tin.put("dienTichM2", "100");
            tin.put("diaChi", "1 Đường Thử");
            tin.put("khuVuc", "Thành phố Hồ Chí Minh");
            tin.put("viDo", "10.7769");
            tin.put("kinhDo", "106.7009");
            return tin;
        }

        private Map<String, Object> tinBan(String truong, Object giaTri) {
            var tin = tinBan();
            tin.put(truong, giaTri);
            return tin;
        }

        private void chiLoiTruong(Map<String, Object> tin, String truong) {
            var ketQua = KiemTraNoiDungTin.kiemTra(tin);
            assertThat(ketQua.hopLe()).isFalse();
            assertThat(ketQua.noiDung()).isNull();
            assertThat(ketQua.loi()).extracting(LoiTruongNoiDung::truong).containsExactly(truong);
        }

        @Test
        @DisplayName("TC_ND_01: tin bán đủ 11 trường hợp lệ")
        void testTinBanHopLe() {
            var ketQua = KiemTraNoiDungTin.kiemTra(tinBan());
            assertThat(ketQua.hopLe()).isTrue();
            assertThat(ketQua.noiDung().loaiGiaoDich()).isEqualTo(LoaiGiaoDich.BAN);
            assertThat(ketQua.noiDung().loaiBds()).isEqualTo(LoaiBds.CAN_HO);
        }

        @Test
        @DisplayName("TC_ND_02: tin cho thuê theo tháng hợp lệ")
        void testTinThueHopLe() {
            var tin = tinBan("loaiGiaoDich", "cho_thue");
            tin.put("donViGia", "vnd_thang");
            tin.put("giaGoc", "15000000");
            assertThat(KiemTraNoiDungTin.kiemTra(tin).hopLe()).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"tieuDe", "moTa", "loaiGiaoDich", "loaiBds", "giaGoc", "donViGia",
                "dienTichM2", "diaChi", "khuVuc", "viDo", "kinhDo"})
        @DisplayName("TC_ND_03: thiếu lần lượt từng trường bắt buộc")
        void testThieuTungTruongBatBuoc(String truong) {
            var tin = tinBan();
            tin.remove(truong);
            chiLoiTruong(tin, truong);
        }

        @ParameterizedTest
        @ValueSource(strings = {"tieuDe", "moTa", "diaChi", "khuVuc"})
        @DisplayName("TC_ND_04: trường văn bản chỉ có khoảng trắng")
        void testTruongChuoiKhoangTrangRong(String truong) {
            chiLoiTruong(tinBan(truong, "   "), truong);
        }

        @Test
        @DisplayName("TC_ND_05: trường lạ bị từ chối")
        void testTruongKhongDuocPhep() {
            chiLoiTruong(tinBan("maliciousField", "x"), "maliciousField");
        }

        @ParameterizedTest
        @CsvSource({"-90,true", "90,true", "0,true", "10.7769,true", "-90.0001,false", "90.0001,false"})
        @DisplayName("TC_ND_06: biên vĩ độ")
        void testBienViDo(String viDo, boolean hopLe) {
            if (hopLe) {
                assertThat(KiemTraNoiDungTin.kiemTra(tinBan("viDo", viDo)).hopLe()).isTrue();
            } else {
                chiLoiTruong(tinBan("viDo", viDo), "viDo");
            }
        }

        @ParameterizedTest
        @CsvSource({"-180,true", "180,true", "0,true", "106.7009,true", "-180.0001,false", "180.0001,false"})
        @DisplayName("TC_ND_07: biên kinh độ")
        void testBienKinhDo(String kinhDo, boolean hopLe) {
            if (hopLe) {
                assertThat(KiemTraNoiDungTin.kiemTra(tinBan("kinhDo", kinhDo)).hopLe()).isTrue();
            } else {
                chiLoiTruong(tinBan("kinhDo", kinhDo), "kinhDo");
            }
        }

        @Test
        @DisplayName("TC_ND_08: tin bán không dùng đơn vị giá theo tháng")
        void testBatTuongThichLoaiVaDonViGia() {
            chiLoiTruong(tinBan("donViGia", "vnd_thang"), "donViGia");
        }
    }

    @Nested
    @DisplayName("KiemTraSoLuongAnh")
    class SoLuongAnh {

        private List<Object> taoAnh(int soLuong) {
            List<Object> anh = new ArrayList<>();
            for (int i = 1; i <= soLuong; i++) {
                anh.add("00000000-0000-4000-8000-%012d".formatted(i));
            }
            return anh;
        }

        private void hopLe(int soLuong) {
            var ketQua = KiemTraSoLuongAnh.kiemTra(taoAnh(soLuong));
            assertThat(ketQua.hopLe()).isTrue();
            assertThat(ketQua.anhIds()).hasSize(soLuong);
        }

        private void biTuChoi(Object anhIds, String thongDiep) {
            var ketQua = KiemTraSoLuongAnh.kiemTra(anhIds);
            assertThat(ketQua.hopLe()).isFalse();
            assertThat(ketQua.loi()).isEqualTo(new LoiTruongNoiDung("anhIds", thongDiep));
        }

        @Test
        @DisplayName("TC_ANH_01: 0 ảnh bị từ chối")
        void testBienDuoi0Anh() {
            biTuChoi(taoAnh(0), "Số ảnh phải từ 1 đến 12.");
        }

        @Test
        @DisplayName("TC_ANH_02: 1 ảnh hợp lệ")
        void testBienDuoi1Anh() {
            hopLe(1);
        }

        @Test
        @DisplayName("TC_ANH_03: 6 ảnh hợp lệ")
        void testGiaTriDanhNghia6Anh() {
            hopLe(6);
        }

        @Test
        @DisplayName("TC_ANH_04: 12 ảnh hợp lệ")
        void testBienTren12Anh() {
            hopLe(12);
        }

        @Test
        @DisplayName("TC_ANH_05: 13 ảnh bị từ chối")
        void testBienTren13Anh() {
            biTuChoi(taoAnh(13), "Số ảnh phải từ 1 đến 12.");
        }

        @Test
        @DisplayName("TC_ANH_06: mã ảnh không phải UUID")
        void testDinhDangUuidKhongHopLe() {
            biTuChoi(List.of("khong-phai-uuid"), "Mỗi phần tử phải là mã ảnh dạng UUID.");
        }

        @Test
        @DisplayName("TC_ANH_07: hai ảnh cùng mã")
        void testTrungLapAnh() {
            var anh = taoAnh(1);
            anh.add(anh.getFirst());
            biTuChoi(anh, "Không được lặp lại cùng một ảnh.");
        }

        @Test
        @DisplayName("TC_ANH_08: null hoặc sai kiểu")
        void testAnhIdsNullHoacSaiKieu() {
            biTuChoi(null, "Trường bắt buộc, không được thiếu hoặc null.");
            biTuChoi("khong-phai-mang", "Trường phải là mảng mã ảnh.");
        }
    }

    @Nested
    @DisplayName("QuyTacQuanLyTin")
    class QuanLyTin {

        private static final UUID V1 = UUID.fromString("00000000-0000-4000-8000-000000000001");
        private static final UUID V2 = UUID.fromString("00000000-0000-4000-8000-000000000002");

        @ParameterizedTest
        @CsvSource({"da_duyet,true", "bi_tu_choi,true", "cho_kiem_duyet,false", "da_xoa,false",
                "bi_go_vi_pham,false", "trang_thai_la,false"})
        @DisplayName("TC_QT_01: trạng thái được sửa")
        void testChoPhepSuaTin(String trangThai, boolean mongDoi) {
            assertThat(QuyTacQuanLyTin.choPhepSua(trangThai)).isEqualTo(mongDoi);
        }

        @Test
        @DisplayName("TC_QT_02: trạng thái null không được sửa")
        void testChoPhepSuaTinNull() {
            assertThat(QuyTacQuanLyTin.choPhepSua(null)).isFalse();
        }

        @ParameterizedTest
        @CsvSource({"cho_kiem_duyet,true", "da_duyet,true", "bi_tu_choi,true", "da_xoa,false", "bi_go_vi_pham,false"})
        @DisplayName("TC_QT_03: trạng thái được xóa")
        void testChoPhepXoaTin(String trangThai, boolean mongDoi) {
            assertThat(QuyTacQuanLyTin.choPhepXoa(trangThai)).isEqualTo(mongDoi);
        }

        @Test
        @DisplayName("TC_QT_04: trạng thái null không được xóa")
        void testChoPhepXoaTinNull() {
            assertThat(QuyTacQuanLyTin.choPhepXoa(null)).isFalse();
        }

        @Test
        @DisplayName("TC_QT_05: khóa lạc quan cần khớp cả ETag và mã phiên bản")
        void testKhoaLacQuanOptimisticLocking() {
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, V1, V1)).isTrue();
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 1, V1, V1)).isFalse();
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, V1, V2)).isFalse();
        }

        @Test
        @DisplayName("TC_QT_06: mã phiên bản hiện tại null")
        void thieuMaHienTai() {
            assertThat(QuyTacQuanLyTin.dungPhienBanDaXem(2, 2, null, V1)).isFalse();
        }
    }

    @Nested
    @DisplayName("HanMucThangHelper và KiemTraAnh")
    class HanMucVaTepAnh {

        @Test
        @DisplayName("TC_HM_01: ranh giới tháng theo giờ Việt Nam")
        void testRanhGioiThangVietNam() {
            assertThat(HanMucThangHelper.dauThangVietNam(Instant.parse("2026-11-30T23:59:59+07:00")))
                    .isEqualTo(LocalDate.of(2026, 11, 1));
            assertThat(HanMucThangHelper.dauThangVietNam(Instant.parse("2026-12-01T00:00:00+07:00")))
                    .isEqualTo(LocalDate.of(2026, 12, 1));
        }

        @ParameterizedTest
        @CsvSource({"0,false", "1,true", "5000000,true", "10000000,true", "10000001,false"})
        @DisplayName("TC_ANH_KT: biên kích thước tệp ảnh")
        void testKichThuocAnhBien(long kichThuoc, boolean mongDoi) {
            assertThat(KiemTraAnh.kichThuocHopLe(kichThuoc)).isEqualTo(mongDoi);
        }
    }
}

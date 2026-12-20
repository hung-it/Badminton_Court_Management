package com.bcm.service;

import com.bcm.dto.response.CourtRevenueResponse;
import com.bcm.dto.response.CourtRevenueResponse.Row;
import com.bcm.dto.response.CourtRevenueResponse.TimeWindow;
import com.bcm.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Tổng hợp doanh thu tiền sân theo sân, lọc theo khu vực, kỳ hóa đơn và giờ chơi rồi sắp xếp, phân trang.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class CourtRevenueService {
    private static final int PAGE_SIZE = 20;
    private final JdbcTemplate jdbc;
    private final RevenueBreakdownService breakdown;

    /**
     * Gom doanh thu tiền sân đã phân bổ theo sân. Áp dụng bộ lọc, kiểu sắp xếp và phân trang trước khi trả kết quả.
     */
    public CourtRevenueResponse report(
            LocalDate from,
            LocalDate to,
            String district,
            String search,
            LocalTime startTime,
            LocalTime endTime,
            String sort,
            int page) {
        if (from == null
                || to == null
                || from.isAfter(to)
                || from.getYear() < 1
                || to.getYear() > 9998
                || ChronoUnit.DAYS.between(from, to) >= 3660)
            throw new BadRequestException("Chọn khoảng ngày hóa đơn hợp lệ, tối đa 3660 ngày");
        if ((startTime == null) != (endTime == null)
                || startTime != null && !startTime.isBefore(endTime))
            throw new BadRequestException("Chọn khung giờ bắt đầu trước giờ kết thúc");
        if (page < 0
                || sort == null
                || !Set.of("REVENUE_DESC", "REVENUE_ASC", "NAME_ASC", "NAME_DESC", "DISTRICT_ASC")
                        .contains(sort))
            throw new BadRequestException("Cách sắp xếp hoặc trang không hợp lệ");
        String area = normalize(district), query = normalize(search);
        if (area.length() > 150 || query.length() > 255)
            throw new BadRequestException("Bộ lọc sân quá dài");

        var courts =
                jdbc.query(
                        "SELECT c.id,c.court_code,c.name,coalesce(nullif(b.name,''),'Chưa có chi nhánh') AS branch_name,"
                                + "coalesce(nullif(b.district,''),nullif(c.district,''),'Chưa rõ khu vực') AS district,c.deleted_at IS NOT NULL AS archived "
                                + "FROM courts c LEFT JOIN branches b ON b.id=c.branch_id",
                        (rs, n) ->
                                new Row(
                                        rs.getObject("id", UUID.class),
                                        rs.getInt("court_code"),
                                        rs.getString("name"),
                                        rs.getString("branch_name"),
                                        rs.getString("district"),
                                        rs.getBoolean("archived"),
                                        BigDecimal.ZERO));
        var amounts = new HashMap<UUID, BigDecimal>();
        BigDecimal unallocated = BigDecimal.ZERO;
        // Phân bổ toàn bộ hóa đơn trước. Việc lọc khung giờ không được phân bổ lại khoản giảm giá.
        for (var slot :
                breakdown.courtSlotAllocations(
                        from.atStartOfDay(), to.plusDays(1).atStartOfDay())) {
            if (slot.courtId() == null) {
                unallocated = unallocated.add(slot.amount());
                continue;
            }
            if (startTime != null
                    && (slot.startTime() == null
                            || slot.endTime() == null
                            || slot.startTime().isBefore(startTime)
                            || slot.endTime().isAfter(endTime))) continue;
            amounts.merge(slot.courtId(), slot.amount(), BigDecimal::add);
        }
        var filtered = new ArrayList<Row>();
        for (var court : courts) {
            BigDecimal amount = amounts.getOrDefault(court.courtId(), BigDecimal.ZERO);
            if (court.archived() && amount.signum() == 0) continue;
            if (!area.isEmpty() && !normalize(court.district()).equals(area)) continue;
            if (!query.isEmpty()
                    && !normalize(
                                    court.courtCode()
                                            + " "
                                            + court.courtName()
                                            + " "
                                            + court.branchName())
                            .contains(query)) continue;
            filtered.add(
                    new Row(
                            court.courtId(),
                            court.courtCode(),
                            court.courtName(),
                            court.branchName(),
                            court.district(),
                            court.archived(),
                            amount));
        }
        var collator = Collator.getInstance(Locale.forLanguageTag("vi"));
        Comparator<Row> name = Comparator.comparing(Row::courtName, collator::compare);
        Comparator<Row> order =
                switch (sort) {
                    case "REVENUE_ASC" -> Comparator.comparing(Row::revenue).thenComparing(name);
                    case "NAME_ASC" -> name;
                    case "NAME_DESC" -> name.reversed();
                    case "DISTRICT_ASC" ->
                            Comparator.comparing(Row::district, collator::compare)
                                    .thenComparing(name);
                    default -> Comparator.comparing(Row::revenue).reversed().thenComparing(name);
                };
        filtered.sort(order.thenComparing(Row::courtId));
        BigDecimal total =
                filtered.stream().map(Row::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        int offset = (int) Math.min((long) page * PAGE_SIZE, filtered.size());
        var rows =
                List.copyOf(
                        filtered.subList(offset, Math.min(offset + PAGE_SIZE, filtered.size())));
        var districts =
                courts.stream().map(Row::district).distinct().sorted(collator::compare).toList();
        var slots =
                jdbc.query(
                        "SELECT DISTINCT t.start_time,t.end_time FROM time_slots t WHERE t.deleted_at IS NULL "
                                + "OR EXISTS(SELECT 1 FROM booking_details bd WHERE bd.time_slot_id=t.id) ORDER BY t.start_time,t.end_time",
                        (rs, n) ->
                                new TimeWindow(
                                        rs.getTime("start_time").toLocalTime(),
                                        rs.getTime("end_time").toLocalTime()));
        return new CourtRevenueResponse(
                from,
                to,
                rows,
                total,
                unallocated,
                page,
                (int) ((filtered.size() + 19L) / PAGE_SIZE),
                filtered.size(),
                districts,
                slots);
    }

    /**
     * Chuẩn hóa từ khóa về chữ thường để so sánh tên sân, cơ sở hoặc khu vực.
     */
    private String normalize(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
}

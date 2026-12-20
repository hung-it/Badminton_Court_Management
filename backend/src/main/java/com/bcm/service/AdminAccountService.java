package com.bcm.service;

import com.bcm.dto.request.AdminAccountUpdateRequest;
import com.bcm.dto.request.AdminAccountCreateRequest;
import com.bcm.exception.*;
import com.bcm.repository.UserRepository;
import com.bcm.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import java.time.LocalDateTime;

/**
 * Tổ chức nghiệp vụ quản trị tài khoản và hồ sơ khách hoặc nhân viên. Kiểm tra quyền và thu hồi token khi khóa tài khoản.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAccountService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final com.bcm.security.WalkInGuestIdentity guest;
    private final org.springframework.security.crypto.password.PasswordEncoder encoder;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private static final String FROM =
            " from users u left join customers c on c.user_id=u.id left join staffs s on s.user_id=u.id ";
    private static final String SELECT =
            "select u.id,u.full_name,u.email,u.phone,coalesce(c.address,u.address) address,u.created_at,"
                    + "u.deleted_at,c.id customer_id,s.id staff_id,s.position,"
                    + "(select string_agg(r.role_name,',' order by case r.role_name when 'ADMIN' then 1"
                    + " when 'STAFF' then 2 else 3 end) from user_roles ur"
                    + " join roles r on r.id=ur.role_id where ur.user_id=u.id) roles,"
                    + "(select count(*) from bookings b where b.customer_id=c.id) booking_count,"
                    + "(select coalesce(sum(i.total_amount),0) from invoices i where i.customer_id=c.id"
                    + " and i.status='PAID' and i.deleted_at is null) total_spent";

    /**
     * Chuyển tài khoản và hồ sơ liên quan thành dữ liệu dòng cho bảng quản trị.
     */
    private Map<String, Object> row(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        var v = new LinkedHashMap<String, Object>();
        for (String key : List.of("id", "email", "phone", "address", "position"))
            v.put(key, rs.getObject(key));
        v.put("fullName", rs.getString("full_name"));
        v.put("createdAt", rs.getObject("created_at", LocalDateTime.class));
        v.put("deletedAt", rs.getObject("deleted_at", LocalDateTime.class));
        v.put("customerId", rs.getObject("customer_id"));
        v.put("staffId", rs.getObject("staff_id"));
        String roles = rs.getString("roles");
        v.put("roles", roles == null ? List.of() : Arrays.asList(roles.split(",")));
        v.put("bookingCount", rs.getLong("booking_count"));
        v.put("totalSpent", rs.getBigDecimal("total_spent"));
        boolean active = rs.getObject("deleted_at") == null,
                protectedGuest = guest.isGuest(rs.getObject("id", UUID.class));
        boolean customer =
                !protectedGuest
                        && v.get("customerId") != null
                        && v.get("roles") instanceof List<?> codes
                        && codes.size() == 1
                        && codes.contains("CUSTOMER");
        v.put("canEdit", active && !protectedGuest);
        v.put("canLock", active && customer);
        v.put("canUnlock", !active && customer);
        return v;
    }

    /**
     * Lập danh sách tài khoản quản trị, áp dụng bộ lọc theo từ khóa, vai trò và trạng thái.
     */
    public Map<String, Object> list(String search, String role, String sort, int page) {
        if (page < 0
                || !List.of("", "ADMIN", "STAFF", "CUSTOMER").contains(role)
                || !List.of("created", "name").contains(sort))
            throw new BadRequestException("Invalid account filter");
        String where =
                " where exists(select 1 from user_roles ur join roles r on r.id=ur.role_id"
                        + " where ur.user_id=u.id and r.role_name in ('ADMIN','STAFF','CUSTOMER'))"
                        + " and (lower(u.full_name) like ? or lower(u.email) like ? or u.phone like ?)"
                        + " and (?='' or exists(select 1 from user_roles ur join roles r on r.id=ur.role_id"
                        + " where ur.user_id=u.id and r.role_name=?))";
        String q = "%" + search.strip().toLowerCase(Locale.ROOT) + "%";
        String order = sort.equals("name") ? "u.full_name,u.id" : "u.created_at desc,u.id";
        var rows =
                jdbc.query(
                        SELECT + FROM + where + " order by " + order + " limit 20 offset ?",
                        this::row,
                        q,
                        q,
                        q,
                        role,
                        role,
                        (long) page * 20);
        long count =
                jdbc.queryForObject(
                        "select count(*)" + FROM + where, Long.class, q, q, q, role, role);
        return Map.of(
                "accounts",
                rows,
                "totalElements",
                count,
                "totalPages",
                (count + 19) / 20,
                "page",
                page);
    }

    /**
     * Đọc thông tin chi tiết của tài khoản và hồ sơ nghiệp vụ liên quan.
     */
    public Map<String, Object> detail(UUID id) {
        var rows = jdbc.query(SELECT + FROM + " where u.id=?", this::row, id);
        if (rows.isEmpty())
            throw new ResourceNotFoundException("Account not found");
        var v = rows.get(0);
        UUID c = (UUID) v.get("customerId");
        v.put(
                "bookings",
                c == null
                        ? List.of()
                        : jdbc.queryForList(
                                "select id,status,court_fee,created_at from bookings where customer_id=?"
                                        + " order by created_at desc,id",
                                c));
        v.put(
                "invoices",
                c == null
                        ? List.of()
                        : jdbc.queryForList(
                                "select id,status,total_amount,created_at from invoices"
                                        + " where customer_id=? and status='PAID'"
                                        + " and deleted_at is null order by created_at desc,id",
                                c));
        return v;
    }

    /**
     * Tạo tài khoản và dữ liệu hồ sơ tương ứng với vai trò được phép gán.
     */
    @Transactional
    public Map<String, Object> create(AdminAccountCreateRequest r) {
        if (r.role() == null || !Set.of("STAFF", "CUSTOMER").contains(r.role()))
            throw new BadRequestException("Chỉ được chọn Thu ngân hoặc Khách hàng.");
        com.bcm.security.CredentialPolicy.requireNewPassword(r.password());
        String email = com.bcm.security.CredentialPolicy.email(r.email()),
                phone = r.phone().strip();
        if ("guest@bcm.com".equals(email) || "0000000000".equals(phone.replaceAll("[^0-9]", "")))
            throw new BadRequestException("Không sử dụng thông tin dành riêng cho khách vãng lai.");
        if (jdbc.queryForObject(
                        "select count(*) from users where lower(email)=?", Long.class, email)
                > 0) throw new DuplicateResourceException("Email đã được sử dụng.");
        var roleIds =
                jdbc.queryForList(
                        "select id from roles where role_name=? and deleted_at is null for share",
                        UUID.class,
                        r.role());
        if (roleIds.size() != 1)
            throw new BadRequestException("Vai trò tài khoản hiện không khả dụng.");
        var account =
                com.bcm.entity.User.builder()
                        .email(email)
                        .passwordHash(encoder.encode(r.password()))
                        .fullName(r.fullName().strip())
                        .phone(phone)
                        .address(r.address())
                        .roles(
                                new HashSet<>(
                                        Set.of(
                                                entityManager.find(
                                                        com.bcm.entity.Role.class,
                                                        roleIds.get(0)))))
                        .build();
        users.saveAndFlush(account);
        if ("STAFF".equals(r.role()))
            jdbc.update(
                    "insert into staffs(id,user_id,full_name,phone,position,created_at,updated_at)"
                            + " values (?,?,?,?,?,?,?)",
                    UUID.randomUUID(),
                    account.getId(),
                    account.getFullName(),
                    phone,
                    "Thu ngân",
                    account.getCreatedAt(),
                    account.getUpdatedAt());
        else
            jdbc.update(
                    "insert into customers(id,user_id,full_name,phone,address,created_at,updated_at)"
                            + " values (?,?,?,?,?,?,?)",
                    UUID.randomUUID(),
                    account.getId(),
                    account.getFullName(),
                    phone,
                    r.address(),
                    account.getCreatedAt(),
                    account.getUpdatedAt());
        return detail(account.getId());
    }

    /**
     * Lấy khóa tài khoản trước khi thay đổi để tránh xung đột với yêu cầu quản trị đồng thời.
     */
    private void lockUser(UUID id) {
        if (jdbc.queryForList("select id from users where id=? for update", UUID.class, id)
                .isEmpty()) throw new ResourceNotFoundException("Account not found");
    }

    /**
     * Cập nhật các thông tin tài khoản được phép thay đổi và đồng bộ dữ liệu hồ sơ liên quan.
     */
    @Transactional
    public void update(UUID id, AdminAccountUpdateRequest r) {
        if ("0000000000".equals(r.phone().strip()))
            throw new BadRequestException("Reserved POS guest phone");
        lockUser(id);
        var u = users.findById(id).orElseThrow();
        entityManager.refresh(u);
        jdbc.queryForList("select id from customers where user_id=? for update", UUID.class, id);
        if (guest.isGuest(u.getId()))
            throw new BadRequestException("Account cannot be edited");
        String email = com.bcm.security.CredentialPolicy.email(r.email());
        if (jdbc.queryForObject(
                        "select count(*) from users where lower(email)=? and id<>?",
                        Long.class,
                        email,
                        id)
                > 0) throw new DuplicateResourceException("Email already registered");
        u.setFullName(r.fullName().strip());
        u.setEmail(email);
        u.setPhone(r.phone().strip());
        u.setAddress(r.address());
        users.saveAndFlush(u);
        jdbc.update(
                "update customers set full_name=?,phone=?,address=?,updated_at=current_timestamp"
                        + " where user_id=?",
                u.getFullName(),
                u.getPhone(),
                u.getAddress(),
                id);
        jdbc.update(
                "update staffs set full_name=?,phone=?,updated_at=current_timestamp where user_id=?",
                u.getFullName(),
                u.getPhone(),
                id);
    }

    /**
     * Khóa tài khoản và cập nhật dữ liệu dùng để thu hồi các token đã cấp khi cần.
     */
    @Transactional
    public void disable(UUID id) {
        setCustomerLocked(id, true);
    }

    /**
     * Mở khóa tài khoản khách hàng qua cùng quy trình quản trị trạng thái.
     */
    @Transactional
    public void unlock(UUID id) {
        setCustomerLocked(id, false);
    }

    /**
     * Đổi trạng thái khóa tài khoản khách hàng sau khi kiểm tra quyền người thực hiện và khóa bản ghi.
     */
    private void setCustomerLocked(UUID id, boolean locked) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        var principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof UserPrincipal p))
            throw new AccessDeniedException("Admin identity required");
        UUID actor = UUID.fromString(p.getId());
        // Kiểm tra quyền ADMIN hiện tại theo thứ tự tuần tự hóa, sau đó khóa hàng của khách hàng đích.
        jdbc.queryForList("select id from roles where role_name='ADMIN' for update", UUID.class);
        if (jdbc.queryForObject(
                        "select count(*) from users u join user_roles ur on ur.user_id=u.id"
                                + " join roles r on r.id=ur.role_id where u.id=?"
                                + " and u.deleted_at is null and r.role_name='ADMIN'",
                        Long.class,
                        actor)
                == 0) throw new AccessDeniedException("Active admin required");
        if (actor.equals(id))
            throw new BadRequestException("Cannot lock your own account");
        lockUser(id);
        var u = users.findById(id).orElseThrow();
        // Trong lúc chờ khóa, một yêu cầu đồng thời có thể đã sửa thực thể đang được quản lý này.
        entityManager.refresh(u);
        if (guest.isGuest(u.getId()))
            throw new BadRequestException("POS guest account is protected");
        if (u.getRoles().size() != 1
                || !u.hasRole("CUSTOMER")
                || jdbc.queryForObject(
                                "select count(*) from customers where user_id=?", Long.class, id)
                        == 0) throw new BadRequestException("Only customer accounts can be locked");
        var customer =
                jdbc.queryForMap("select deleted_at from customers where user_id=? for update", id);
        if ((u.getDeletedAt() != null) == locked && (customer.get("deleted_at") != null) == locked)
            return;
        LocalDateTime now = LocalDateTime.now();
        // Cập nhật nguyên tử mốc thu hồi token lưu trong DB. Sửa hồ sơ không làm đổi mốc này.
        LocalDateTime deletedAt = locked ? now : null;
        jdbc.update(
                "update users set deleted_at=?,updated_at=?,token_version=token_version+1 where id=?",
                deletedAt,
                now,
                id);
        jdbc.update(
                "update customers set deleted_at=?,updated_at=? where user_id=?",
                deletedAt,
                now,
                id);
        entityManager.refresh(u);
    }
}

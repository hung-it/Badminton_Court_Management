package com.bcm.service;

import com.bcm.dto.response.CourtRevenueResponse;
import com.bcm.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"booking.expiration-enabled=false","booking.auto-checkout.enabled=false"})
@AutoConfigureMockMvc
@Transactional(isolation=Isolation.REPEATABLE_READ)
@EnabledIfEnvironmentVariable(named="BCM_TEST_DB_URL",matches="jdbc:postgresql:.*")
class CourtRevenuePostgresTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",()->System.getenv("BCM_TEST_DB_URL"));
        r.add("spring.datasource.username",()->System.getenv("BCM_TEST_DB_USERNAME"));
        r.add("spring.datasource.password",()->System.getenv("BCM_TEST_DB_PASSWORD"));
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired CourtRevenueService service;
    @Autowired RevenueBreakdownService breakdown;
    @Autowired MockMvc mvc;
    final LocalDate day=LocalDate.of(2076,4,30);
    UUID customer,branchA,branchB,a,b,c,booking,invoice;
    String marker;
    int code;

    @BeforeEach void fixtures() {
        marker="CourtReport-"+UUID.randomUUID();
        code=java.util.concurrent.ThreadLocalRandom.current().nextInt(20_000_000,90_000_000);
        UUID uid=UUID.randomUUID();customer=UUID.randomUUID();branchA=UUID.randomUUID();branchB=UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,password_hash,full_name,phone) VALUES (?,?,'!','Court report','0900000911')",uid,uid+"@court-report.test");
        jdbc.update("INSERT INTO customers(id,user_id,full_name,phone) VALUES (?,?,'Court report','0900000911')",customer,uid);
        for(UUID branch:List.of(branchA,branchB))jdbc.update("INSERT INTO branches(id,code,name,district,address) VALUES (?,?,?,?,?)",branch,branch.toString(),marker+" branch",branch.equals(branchA)?"Quận 7":"Bình Thạnh","Test address");
        a=court("A",branchA,1);b=court("B",branchB,1);c=court("C",branchA,2);
        booking=UUID.randomUUID();invoice=UUID.randomUUID();
        jdbc.update("INSERT INTO bookings(id,customer_id,status,court_fee,discount_amount) VALUES (?,?,'COMPLETED',400,40)",booking,customer);
        slot(a,"08:00",100);slot(a,"09:00",200);slot(b,"08:00",100);
        jdbc.update("INSERT INTO invoices(id,booking_id,customer_id,status,payment_method,court_fee,product_fee,discount_amount,total_amount,created_at) VALUES (?,?,?,'PAID','CASH',400,100,140,360,?)",invoice,booking,customer,day.atStartOfDay());
        UUID category=UUID.randomUUID(),product=UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,category_name) VALUES (?,?)",category,marker);
        jdbc.update("INSERT INTO products(id,category_id,name,type,price,unit) VALUES (?,?,?,'GOODS',100,'unit')",product,category,marker);
        jdbc.update("INSERT INTO invoice_details(invoice_id,product_id,quantity,unit_price,discount_amount,discount_percent,product_type) VALUES (?,?,1,100,20,20,'GOODS')",invoice,product);
    }
    UUID court(String suffix,UUID branch,int number) {
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO courts(id,court_code,branch_id,court_number,name,type,status,base_price) VALUES (?,?,?,?,?,'STANDARD_MAT','AVAILABLE',100)",id,code++,branch,number,marker+" "+suffix);
        return id;
    }
    void slot(UUID court,String time,int price) {
        UUID slot=jdbc.queryForObject("SELECT id FROM time_slots WHERE start_time=? AND deleted_at IS NULL",UUID.class,LocalTime.parse(time));
        jdbc.update("INSERT INTO booking_details(booking_id,court_id,time_slot_id,booking_date,price) VALUES (?,?,?,'2075-12-01',?)",booking,court,slot,price);
    }
    CourtRevenueResponse report(String district,LocalTime from,LocalTime to,String sort,int page) {
        return service.report(day,day,district,marker,from,to,sort,page);
    }
    BigDecimal revenue(CourtRevenueResponse report,UUID id) {
        return report.courts().stream().filter(r->r.courtId().equals(id)).findFirst().orElseThrow().revenue();
    }

    @Test void reconcilesWithTopCourtsAndPreservesDiscountsBeforeFilteringSlots() {
        var all=report("",null,null,"REVENUE_DESC",0);
        assertThat(all.courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(a,b,c);
        assertThat(all.totalRevenue()).isEqualByComparingTo("294.55");
        assertThat(revenue(all,a)).isEqualByComparingTo("220.91");
        assertThat(revenue(all,b)).isEqualByComparingTo("73.64");
        assertThat(revenue(all,c)).isEqualByComparingTo("0");
        assertThat(breakdown.dashboard(day,day).topCourts().stream().map(RevenueBreakdownService.DashboardSlice::amount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo(all.totalRevenue());
        var hour=report("Quận 7",LocalTime.of(9,0),LocalTime.of(10,0),"REVENUE_DESC",0);
        assertThat(hour.courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(a,c);
        assertThat(hour.totalRevenue()).isEqualByComparingTo("147.27");
        assertThat(all.timeSlots()).anySatisfy(slot->{assertThat(slot.startTime()).isEqualTo(LocalTime.of(9,0));assertThat(slot.endTime()).isEqualTo(LocalTime.of(10,0));});
        assertThat(all.districts()).contains("Quận 7","Bình Thạnh");
    }

    @Test void usesInclusiveInvoiceDatesAndIgnoresUnpaidDeletedAndOutOfRangeInvoices() {
        jdbc.update("INSERT INTO invoices(booking_id,customer_id,status,payment_method,court_fee,product_fee,total_amount,created_at) VALUES (?,?,'DRAFT',NULL,999,0,999,?)",booking,customer,day.atTime(12,0));
        jdbc.update("INSERT INTO invoices(booking_id,customer_id,status,payment_method,court_fee,product_fee,total_amount,created_at,deleted_at) VALUES (?,?,'PAID','CASH',999,0,999,?,CURRENT_TIMESTAMP)",booking,customer,day.atTime(12,0));
        jdbc.update("INSERT INTO invoices(booking_id,customer_id,status,payment_method,court_fee,product_fee,total_amount,created_at) VALUES (?,?,'PAID','CASH',400,0,360,?)",booking,customer,day.plusDays(1).atStartOfDay());
        jdbc.update("UPDATE invoices SET created_at=? WHERE id=?",day.atTime(23,59,59),invoice);
        assertThat(report("",null,null,"REVENUE_DESC",0).totalRevenue()).isEqualByComparingTo("294.55");
        var playDate=LocalDate.of(2075,12,1);
        assertThat(service.report(playDate,playDate,"",marker,null,null,"REVENUE_DESC",0).totalRevenue()).isZero();
    }

    @Test void multipleInvoicesDoNotDuplicateBookingSlotsAndUnassignedMoneyStaysSeparate() {
        jdbc.update("INSERT INTO invoices(booking_id,parent_invoice_id,customer_id,status,payment_method,court_fee,product_fee,total_amount,created_at) VALUES (?,?,?,'PAID','CASH',0,20,20,?)",booking,invoice,customer,day.atTime(10,0));
        assertThat(breakdown.courtSlotAllocations(day.atStartOfDay(),day.plusDays(1).atStartOfDay())).hasSize(3);
        jdbc.update("INSERT INTO invoices(customer_id,status,payment_method,court_fee,product_fee,total_amount,created_at) VALUES (?,'PAID','CASH',10,0,10,?)",customer,day.atTime(11,0));
        var result=report("",null,null,"REVENUE_DESC",0);
        assertThat(result.totalRevenue()).isEqualByComparingTo("294.55");
        assertThat(result.unallocatedRevenue()).isEqualByComparingTo("10");
    }

    @Test void supportsSearchSortingEmptyResultsAndArchivedCourtsWithHistory() {
        assertThat(report("",null,null,"REVENUE_ASC",0).courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(c,b,a);
        assertThat(report("",null,null,"NAME_DESC",0).courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(c,b,a);
        assertThat(report("",null,null,"DISTRICT_ASC",0).courts().get(0).courtId()).isEqualTo(b);
        var byCode=service.report(day,day,"",""+(code-3),null,null,"NAME_ASC",0);
        assertThat(byCode.courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(a);
        assertThat(service.report(day,day,"",marker+" missing",null,null,"NAME_ASC",0).courts()).isEmpty();
        jdbc.update("UPDATE courts SET deleted_at=CURRENT_TIMESTAMP WHERE id IN (?,?)",a,c);
        var history=report("",null,null,"NAME_ASC",0);
        assertThat(history.courts()).extracting(CourtRevenueResponse.Row::courtId).containsExactly(a,b);
        assertThat(history.courts().get(0).archived()).isTrue();
    }

    @Test void paginationHasStableRowsAndTotalsCoverAllMatchingCourts() {
        for(int i=0;i<21;i++)court("X"+String.format("%02d",i),branchA,i+3);
        var first=report("",null,null,"NAME_ASC",0);
        var second=report("",null,null,"NAME_ASC",1);
        assertThat(first.totalElements()).isEqualTo(24);assertThat(first.totalPages()).isEqualTo(2);
        assertThat(first.courts()).hasSize(20);assertThat(second.courts()).hasSize(4);
        assertThat(first.totalRevenue()).isEqualByComparingTo(second.totalRevenue()).isEqualByComparingTo("294.55");
        assertThat(first.courts().stream().map(CourtRevenueResponse.Row::courtId).toList()).doesNotContainAnyElementsOf(second.courts().stream().map(CourtRevenueResponse.Row::courtId).toList());
        assertThat(report("",null,null,"NAME_ASC",Integer.MAX_VALUE).courts()).isEmpty();
    }

    @Test void rejectsInvalidFiltersAndOnlyAdminCanReadTheEndpoint() throws Exception {
        assertThatThrownBy(()->service.report(day,day.minusDays(1),"","",null,null,"REVENUE_DESC",0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(()->service.report(day,day.plusDays(3660),"","",null,null,"REVENUE_DESC",0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(()->report("",LocalTime.NOON,null,"REVENUE_DESC",0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(()->report("",LocalTime.NOON,LocalTime.of(9,0),"REVENUE_DESC",0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(()->report("",null,null,"invalid",0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(()->report("",null,null,"REVENUE_DESC",-1)).isInstanceOf(BadRequestException.class);
        mvc.perform(get("/analytics/courts").param("from",day.toString()).param("to",day.toString()).param("search",marker).with(user("reader").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalRevenue").value(294.55));
        for(String role:List.of("STAFF","CUSTOMER"))mvc.perform(get("/analytics/courts").param("from",day.toString()).param("to",day.toString()).with(user("reader").roles(role))).andExpect(status().isForbidden());
        mvc.perform(get("/analytics/courts").param("from",day.toString()).param("to",day.toString())).andExpect(status().isUnauthorized());
    }
}

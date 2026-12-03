package com.bcm.service;

import com.bcm.dto.request.AdminAccountCreateRequest;
import com.bcm.dto.request.LoginRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"booking.expiration-enabled=false","booking.auto-checkout.enabled=false"})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="BCM_TEST_DB_URL",matches="jdbc:postgresql:.*")
class AdminAccountCreationPostgresTest {
    @DynamicPropertySource static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",()->System.getenv("BCM_TEST_DB_URL"));
        r.add("spring.datasource.username",()->System.getenv("BCM_TEST_DB_USERNAME"));
        r.add("spring.datasource.password",()->System.getenv("BCM_TEST_DB_PASSWORD"));
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired AuthService auth;
    @Autowired DataSource dataSource;
    String prefix;
    @BeforeEach void batch(){prefix="acct-create-"+UUID.randomUUID()+"-";}
    @AfterEach void cleanup(){
        jdbc.update("delete from staffs where user_id in (select id from users where email like ?)",prefix+"%");
        jdbc.update("delete from customers where user_id in (select id from users where email like ?)",prefix+"%");
        jdbc.update("delete from users where email like ?",prefix+"%");
    }
    Map<String,Object> body(String role,String name) {
        var body=new LinkedHashMap<String,Object>();
        body.put("fullName"," Account test ");body.put("email",prefix+name+"@account.test");
        body.put("phone","0987654321");body.put("address","Test address");body.put("password","Account123!");body.put("role",role);
        return body;
    }
    org.springframework.test.web.servlet.ResultActions create(Map<String,Object> body) throws Exception {
        return mvc.perform(post("/admin/accounts").with(user("creator").roles("ADMIN")).contentType("application/json").content(mapper.writeValueAsBytes(body)));
    }
    int count(String table,UUID id){return jdbc.queryForObject("select count(*) from "+table+" where user_id=?",Integer.class,id);}

    @ParameterizedTest @ValueSource(strings={"STAFF","CUSTOMER"})
    void createsExactlyOneRoleAndItsMatchingProfileAndSupportsLogin(String role) throws Exception {
        var request=body(role,"valid");request.put("email",request.get("email").toString().toUpperCase(Locale.ROOT));
        String response=create(request).andExpect(status().isCreated()).andExpect(jsonPath("$.data.roles[0]").value(role))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("Account123!","passwordHash","password_hash");
        UUID id=UUID.fromString(mapper.readTree(response).path("data").path("id").asText());
        assertThat(count("user_roles",id)).isEqualTo(1);
        assertThat(count("staffs",id)).isEqualTo(role.equals("STAFF")?1:0);
        assertThat(count("customers",id)).isEqualTo(role.equals("CUSTOMER")?1:0);
        String profile=role.equals("STAFF")?"staffs":"customers";
        assertThat(jdbc.queryForObject("select p.created_at=u.created_at and p.updated_at=u.updated_at from "+profile+" p join users u on u.id=p.user_id where u.id=?",Boolean.class,id)).isTrue();
        String hash=jdbc.queryForObject("select password_hash from users where id=?",String.class,id);
        assertThat(encoder.matches("Account123!",hash)).isTrue();
        assertThat(jdbc.queryForObject("select full_name from users where id=?",String.class,id)).isEqualTo("Account test");
        var login=auth.login(new LoginRequest(prefix+"valid@account.test","Account123!"));
        assertThat(login.getUser().getRoles()).containsExactly(role);
        mvc.perform(get("/users/me").header("Authorization","Bearer "+login.getAccessToken())).andExpect(status().isOk());
        mvc.perform(get("/pos/products").header("Authorization","Bearer "+login.getAccessToken()))
                .andExpect(status().is(role.equals("STAFF")?200:403));
        if(role.equals("STAFF"))assertThat(jdbc.queryForObject("select position from staffs where user_id=?",String.class,id)).isEqualTo("Thu ngân");
    }

    @Test void rejectsAdminUnknownMissingRolesAndInvalidCredentialsWithoutWrites() throws Exception {
        for(String role:Arrays.asList("ADMIN","STAFF,CUSTOMER","staff","",null))create(body(role,"invalid")).andExpect(status().isBadRequest());
        for(String password:Arrays.asList(null,"short","é".repeat(37))) {
            var request=body("STAFF","password");request.put("password",password);create(request).andExpect(status().isBadRequest());
        }
        var guest=body("CUSTOMER","guest");guest.put("phone","000 000 0000");create(guest).andExpect(status().isBadRequest());
        var invalid=body("STAFF","invalid-email");invalid.put("email","invalid");create(invalid).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from users where email like ?",Integer.class,prefix+"%")).isZero();
        assertThat(new AdminAccountCreateRequest("Test","private@email.test","0987654321",null,"Secret123!","STAFF").toString()).doesNotContain("Secret123!","private@email.test");
    }

    @Test void onlyAdminCanCreateAccounts() throws Exception {
        var request=body("STAFF","forbidden");
        for(String role:List.of("STAFF","CUSTOMER"))mvc.perform(post("/admin/accounts").with(user("reader").roles(role)).contentType("application/json").content(mapper.writeValueAsBytes(request))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/accounts").contentType("application/json").content(mapper.writeValueAsBytes(request))).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from users where email like ?",Integer.class,prefix+"%")).isZero();
    }

    @Test void duplicateEmailNeverChangesExistingPasswordRoleOrHistoryIdentity() throws Exception {
        var request=body("CUSTOMER","duplicate");
        var response=create(request).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id=UUID.fromString(mapper.readTree(response).path("data").path("id").asText());
        var before=jdbc.queryForMap("select * from users where id=?",id);
        request.put("role","STAFF");request.put("password","Other123!");request.put("email",request.get("email").toString().toUpperCase(Locale.ROOT));
        create(request).andExpect(status().isConflict());
        assertThat(jdbc.queryForMap("select * from users where id=?",id)).isEqualTo(before);
        assertThat(count("customers",id)).isEqualTo(1);assertThat(count("staffs",id)).isZero();
        jdbc.update("update users set deleted_at=current_timestamp where id=?",id);
        create(request).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from users where email like ?",Integer.class,prefix+"%")).isEqualTo(1);
    }

    @Test void profileFailureRollsBackUserAndRoleLink() throws Exception {
        String function="test_staff_failure_"+UUID.randomUUID().toString().replace("-","");
        jdbc.execute("create function "+function+"() returns trigger language plpgsql as $$ begin if new.full_name='Account test' then raise exception 'test profile failure' using errcode='23514'; end if; return new; end $$");
        jdbc.execute("create trigger "+function+" before insert on staffs for each row execute function "+function+"()");
        int links=jdbc.queryForObject("select count(*) from user_roles",Integer.class);
        try {
            create(body("STAFF","rollback")).andExpect(status().isConflict());
            assertThat(jdbc.queryForObject("select count(*) from users where email like ?",Integer.class,prefix+"%")).isZero();
            assertThat(jdbc.queryForObject("select count(*) from user_roles",Integer.class)).isEqualTo(links);
        } finally {jdbc.execute("drop trigger "+function+" on staffs");jdbc.execute("drop function "+function+"()");}
    }

    @Test void concurrentRoleChoicesForOneEmailCommitOneCompleteAccount() throws Exception {
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try(var holder=dataSource.getConnection()) {
            holder.setAutoCommit(false);int pid;
            try(var sql=holder.createStatement();var rows=sql.executeQuery("select pg_backend_pid()")){rows.next();pid=rows.getInt(1);}
            try(var sql=holder.createStatement()){sql.executeQuery("select id from roles where role_name in ('STAFF','CUSTOMER') order by id for update").close();}
            List<Future<Integer>> results=new ArrayList<>();
            try {
                for(String role:List.of("STAFF","CUSTOMER"))results.add(pool.submit(()->{ready.countDown();start.await();return create(body(role,"race")).andReturn().getResponse().getStatus();}));
                assertThat(ready.await(5,TimeUnit.SECONDS)).isTrue();start.countDown();
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);int blocked=0;
                while(System.nanoTime()<deadline){blocked=jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and ?=any(pg_blocking_pids(pid))",Integer.class,pid);if(blocked>=2)break;Thread.sleep(20);}
                assertThat(blocked).isGreaterThanOrEqualTo(2);holder.commit();
                assertThat(List.of(results.get(0).get(15,TimeUnit.SECONDS),results.get(1).get(15,TimeUnit.SECONDS))).containsExactlyInAnyOrder(201,409);
            } finally {holder.rollback();start.countDown();}
        } finally {pool.shutdownNow();pool.awaitTermination(10,TimeUnit.SECONDS);}
        UUID id=jdbc.queryForObject("select id from users where email=?",UUID.class,prefix+"race@account.test");
        assertThat(count("user_roles",id)).isEqualTo(1);
        String role=jdbc.queryForObject("select r.role_name from user_roles ur join roles r on r.id=ur.role_id where ur.user_id=?",String.class,id);
        assertThat(count("staffs",id)).isEqualTo(role.equals("STAFF")?1:0);
        assertThat(count("customers",id)).isEqualTo(role.equals("CUSTOMER")?1:0);
    }

    @Test void publicRegistrationStillCannotChooseStaffOrAdmin() throws Exception {
        for(String role:List.of("STAFF","ADMIN")) {
            var request=body(role,"public-"+role);request.put("fullName","Public test");
            mvc.perform(post("/auth/register").contentType("application/json").content(mapper.writeValueAsBytes(request)))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.data.user.roles[0]").value("CUSTOMER"));
        }
    }
}

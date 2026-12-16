package com.portfolio.booking;

import com.portfolio.booking.tenant.TenantMembershipService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
        classes = BookingPlatformApplication.class,
        properties = {
                "spring.autoconfigure.exclude="
                        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
                        + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration",
                "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example.test",
                "spring.security.oauth2.resourceserver.jwt.audiences=booking-api"
        })
class BookingPlatformApplicationTests {

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipService memberships;

    @Test
    void contextLoads() {
    }
}

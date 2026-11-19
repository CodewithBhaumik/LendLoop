package com.lendloop;

import com.lendloop.trust.TrustDtos;
import com.lendloop.trust.TrustSafetyService;
import com.lendloop.user.AuthService;
import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Loads the synthetic demo data (profile "demo") into PostgreSQL and checks that it is
 * internally consistent and tells the intended Trust &amp; Safety stories.
 */
@SpringBootTest(properties = "lendloop.maintenance-initial-delay-ms=86400000")
@ActiveProfiles("demo")
@AutoConfigureEmbeddedDatabase(provider = AutoConfigureEmbeddedDatabase.DatabaseProvider.ZONKY)
class DemoDataTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TrustSafetyService trust;
    @Autowired private AuthService auth;

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void demoDataIsSyntheticAndConsistent() {
        assertThat(count("SELECT COUNT(*) FROM users WHERE role = 'STUDENT'")).isEqualTo(50);
        assertThat(count("SELECT COUNT(*) FROM users WHERE NOT demo OR email NOT LIKE '%.test'")).isZero();
        assertThat(count("SELECT COUNT(*) FROM listings")).isBetween(60, 100);
        assertThat(count("SELECT COUNT(*) FROM listings i WHERE status = 'SOLD' AND NOT EXISTS "
                + "(SELECT 1 FROM sales s WHERE s.listing_id = i.id AND s.status = 'COMPLETED')")).isZero();
        assertThat(count("SELECT COUNT(*) FROM listings i WHERE status = 'RESERVED' AND NOT EXISTS "
                + "(SELECT 1 FROM sales s WHERE s.listing_id = i.id AND s.status = 'AWAITING_HANDOFF')")).isZero();
        assertThat(count("SELECT COUNT(*) FROM rentals t WHERE t.status = 'RETURNED' AND t.security_deposit > 0 AND "
                + "t.security_deposit <> (SELECT COALESCE(SUM(amount), 0) FROM payments p WHERE p.rental_id = t.id "
                + "AND (p.purpose = 'DEPOSIT_REFUND' OR p.method = 'DEPOSIT_ADJUSTMENT'))")).isZero();
        assertThat(count("SELECT COUNT(*) FROM offers WHERE status = 'PENDING' AND expires_at <= LOCALTIMESTAMP")).isZero();
        assertThat(count("SELECT COUNT(*) FROM listings WHERE status = 'AVAILABLE' AND expires_at <= LOCALTIMESTAMP")).isZero();
        assertThat(count("SELECT COUNT(*) FROM negotiations n JOIN listings i ON i.id = n.listing_id "
                + "WHERE n.created_at < i.created_at")).isZero();
        assertThat(count("SELECT (SELECT COUNT(*) FROM messages WHERE created_at > LOCALTIMESTAMP) "
                + "+ (SELECT COUNT(*) FROM payments WHERE paid_at > LOCALTIMESTAMP) "
                + "+ (SELECT COUNT(*) FROM rentals WHERE picked_up_at > LOCALTIMESTAMP OR returned_at > LOCALTIMESTAMP)")).isZero();
        assertThat(count("SELECT COUNT(*) FROM rentals WHERE status = 'RETURNED' AND CAST(returned_at AS DATE) > end_date"))
                .isEqualTo(3);
        assertThat(count("SELECT COUNT(*) FROM listings WHERE headline_price <> CASE listing_type WHEN 'SALE' THEN sale_price "
                + "WHEN 'RENT' THEN rent_daily ELSE 0 END")).isZero();
    }

    @Test
    void demoAccountsCanSignInAndTheRiskQueueTellsTheIntendedStories() {
        assertThat(auth.login("aarav.sharma@thapar.test", "Student@123").getFullName()).isEqualTo("Aarav Sharma");
        assertThat(auth.login("admin@thapar.test", "Admin@123").isAdmin()).isTrue();

        trust.scan();
        Map<String, TrustDtos.AccountRisk> queue = trust.accounts(true).stream()
                .collect(Collectors.toMap(TrustDtos.AccountRisk::name, r -> r));
        assertThat(queue.get("Vikram Rathore").priority()).isEqualTo("HIGH");
        assertThat(queue.get("Vikram Rathore").reasons()).contains("Suspicious duplicate listings");
        assertThat(queue.get("Karan Malhotra").status()).isEqualTo("SUSPENDED");
        assertThat(queue.get("Nikhil Bansal").reasons()).containsExactly("Repeated late or missing returns");
        assertThat(queue.get("Yash Thakur").reasons()).containsExactly("Possible rating manipulation");
        assertThat(queue.get("Ishaan Khanna").reasons()).containsExactly("Excessive cancellations");
        assertThat(queue.get("Sahil Arora").reasons()).containsExactly("Details shared with other accounts");
        assertThat(queue).doesNotContainKey("Tanvi Arora");
        List<String> normalStudents = List.of("Aarav Sharma", "Priya Patel", "Aditya Verma", "Kabir Singh");
        assertThat(queue.keySet()).doesNotContainAnyElementsOf(normalStudents);
    }
}

package com.lendloop;

import com.lendloop.listing.Listing;
import com.lendloop.listing.ListingDtos;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;

/**
 * Base class for tests that run against a real PostgreSQL (embedded, started by the zonky test
 * library). Every test method gets a freshly migrated database plus the accounts in fixture.sql.
 */
@SpringBootTest(properties = {
        "lendloop.maintenance-initial-delay-ms=86400000",
        "lendloop.uploads-dir=target/test-uploads"})
@AutoConfigureEmbeddedDatabase(provider = AutoConfigureEmbeddedDatabase.DatabaseProvider.ZONKY,
        refresh = AutoConfigureEmbeddedDatabase.RefreshMode.AFTER_EACH_TEST_METHOD)
@Sql("/fixture.sql")
public abstract class IntegrationTest {

    protected static final String ADMIN = "admin@thapar.test";
    protected static final String AARAV = "aarav@thapar.test";
    protected static final String BELA = "bela@thapar.test";
    protected static final String CHIRAG = "chirag@thapar.test";
    protected static final String DEV = "dev@thapar.test";
    protected static final String ESHA = "esha@thapar.test";

    @Autowired
    protected UserRepository users;
    @Autowired
    protected JdbcTemplate jdbc;

    protected User user(String email) {
        return users.findByEmail(email).orElseThrow();
    }

    protected static BigDecimal rs(long rupees) {
        return BigDecimal.valueOf(rupees).setScale(2);
    }

    protected static ListingDtos.ListingRequest sale(String title, long price, boolean negotiable) {
        return new ListingDtos.ListingRequest(title, "A well kept " + title.toLowerCase() + " for campus use.", 1L,
                Listing.Condition.GOOD, Listing.Type.SALE, rs(price), null, null, null, null, null, null, negotiable, 1L, null, null);
    }

    protected static ListingDtos.ListingRequest rent(String title, long daily, Long weekly, long deposit, long lateFee, int min, int max) {
        return new ListingDtos.ListingRequest(title, "A well kept " + title.toLowerCase() + " for campus use.", 1L,
                Listing.Condition.GOOD, Listing.Type.RENT, null, rs(daily), weekly == null ? null : rs(weekly), rs(deposit),
                rs(lateFee), min, max, true, 1L, null, null);
    }

    protected static ListingDtos.ListingRequest free(String title, int maxDays) {
        return new ListingDtos.ListingRequest(title, "A well kept " + title.toLowerCase() + " for campus use.", 1L,
                Listing.Condition.GOOD, Listing.Type.FREE, null, null, null, null, null, 1, maxDays, false, 1L, null, null);
    }
}

package com.stockline.support;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.service.InventoryService;
import com.stockline.location.domain.Location;
import com.stockline.location.domain.LocationType;
import com.stockline.location.service.LocationService;
import com.stockline.security.domain.Role;
import com.stockline.security.service.AuthService;
import com.stockline.security.service.CurrentUser;
import com.stockline.security.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Full application on a real PostgreSQL shared by all tests; tables are emptied before each one. */
@SpringBootTest(properties = {
        "stockline.security.jwt-secret=test-secret-0123456789-0123456789-0123",
        // "-" disables a scheduled job
        "stockline.reports.weekly-cron=-",
        "stockline.reports.monthly-cron=-",
        "stockline.reports.snapshot-cron=-"
})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");
    protected static final String PASSWORD = "password123";

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected ProductService products;
    @Autowired protected LocationService locations;
    @Autowired protected UserService users;
    @Autowired protected AuthService auth;
    @Autowired protected InventoryService inventory;

    protected Location warehouse;
    protected Location store;
    protected Location otherStore;
    protected CurrentUser admin;
    protected CurrentUser warehouseManager;
    protected CurrentUser manager;
    protected CurrentUser seller;

    @BeforeEach
    void baseData() {
        jdbc.execute("""
                TRUNCATE location, app_user, product, supplier, stock_level, stock_movement, sale, sale_line,
                transfer, transfer_line, purchase_order, purchase_order_line, stock_snapshot_daily, weekly_report
                RESTART IDENTITY
                """);
        warehouse = locations.create("WH", "Entrepôt", LocationType.WAREHOUSE, null);
        store = locations.create("S1", "Boutique 1", LocationType.STORE, null);
        otherStore = locations.create("S2", "Boutique 2", LocationType.STORE, null);
        admin = user("admin@test.io", Role.ADMIN, null);
        warehouseManager = user("wh@test.io", Role.MANAGER, warehouse.getId());
        manager = user("manager@test.io", Role.MANAGER, store.getId());
        seller = user("seller@test.io", Role.SELLER, store.getId());
    }

    protected CurrentUser user(String email, Role role, Long locationId) {
        return CurrentUser.of(users.create(email, PASSWORD, role, locationId));
    }

    protected Product product(String sku, long price, long threshold) {
        return products.create(sku, "Produit " + sku, "Test", price, "XAF", threshold);
    }

    protected Product stocked(String sku, Location location, long quantity) {
        Product product = product(sku, 100, 0);
        addStock(product, location, quantity);
        return product;
    }

    protected void addStock(Product product, Location location, long quantity) {
        inventory.adjust(admin, location.getId(), product.getId(), MovementType.ADJUSTMENT, quantity, "Stock initial");
    }

    protected long stockOf(Product product, Location location) {
        return jdbc.queryForObject("""
                select coalesce(sum(quantity), 0) from stock_level where product_id = ? and location_id = ?
                """, Long.class, product.getId(), location.getId());
    }

    /** F4: for every product and location, the sum of movements is the current stock. */
    protected void assertJournalMatchesStock() {
        Long differences = jdbc.queryForObject("""
                select count(*)
                from (select product_id, location_id, sum(quantity_delta) total
                      from stock_movement group by product_id, location_id) m
                full join stock_level s using (product_id, location_id)
                where coalesce(m.total, 0) <> coalesce(s.quantity, 0)
                """, Long.class);
        assertThat(differences).isZero();
    }

    /** Sends a request as the given user, with a real token. */
    protected ResultActions call(CurrentUser user, HttpMethod method, String url, String body, String... headers)
            throws Exception {
        MockHttpServletRequestBuilder request = request(method, url)
                .header("Authorization", "Bearer " + auth.login(user.email(), PASSWORD).token());
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    protected ResultActions get(CurrentUser user, String url) throws Exception {
        return call(user, HttpMethod.GET, url, null);
    }

    protected ResultActions post(CurrentUser user, String url, String body, String... headers) throws Exception {
        return call(user, HttpMethod.POST, url, body, headers);
    }

    protected ResultActions patch(CurrentUser user, String url, String body) throws Exception {
        return call(user, HttpMethod.PATCH, url, body);
    }
}

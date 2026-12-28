package com.stockline.demo;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.location.domain.LocationType;
import com.stockline.location.service.LocationService;
import com.stockline.purchasing.domain.PurchaseOrderLine;
import com.stockline.purchasing.service.PurchasingService;
import com.stockline.reporting.domain.Period;
import com.stockline.reporting.service.ReportService;
import com.stockline.security.domain.Role;
import com.stockline.security.repository.AppUserRepository;
import com.stockline.security.service.CurrentUser;
import com.stockline.security.service.UserService;
import com.stockline.transfer.service.TransferService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Sample data for the "demo" profile, written only in an empty database: about three months of sales
 * in three hardware stores, with a three-day stockout last week to show the alert in the weekly report.
 */
@Component
@Profile("demo")
@Order(1)
class DemoData implements ApplicationRunner {

    static final String PASSWORD = "demo1234";
    private static final int DAYS = 95;

    private final AppUserRepository userRepository;
    private final UserService users;
    private final LocationService locations;
    private final ProductService products;
    private final TransferService transfers;
    private final PurchasingService purchasing;
    private final ReportService reports;
    private final JdbcTemplate jdbc;
    private final ZoneId zone;

    /** Fixed seed: the demo is the same on every machine. */
    private final Random random = new Random(42);

    DemoData(AppUserRepository userRepository, UserService users, LocationService locations,
             ProductService products, TransferService transfers, PurchasingService purchasing,
             ReportService reports, JdbcTemplate jdbc, @Value("${stockline.reports.timezone}") ZoneId zone) {
        this.userRepository = userRepository;
        this.users = users;
        this.locations = locations;
        this.products = products;
        this.transfers = transfers;
        this.purchasing = purchasing;
        this.reports = reports;
        this.jdbc = jdbc;
        this.zone = zone;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        Long warehouse = locations.create("PLT-01", "Plateforme de Vénissieux", LocationType.WAREHOUSE,
                "Zone industrielle, Vénissieux").getId();
        Long lyon = locations.create("MAG-01", "Magasin de Lyon", LocationType.STORE, "Lyon").getId();
        Long grenoble = locations.create("MAG-02", "Magasin de Grenoble", LocationType.STORE, "Grenoble").getId();
        Long saintEtienne = locations.create("MAG-03", "Magasin de Saint-Étienne", LocationType.STORE,
                "Saint-Étienne").getId();

        CurrentUser admin = user("admin@stockline.demo", Role.ADMIN, null);
        CurrentUser warehouseManager = user("plateforme@stockline.demo", Role.MANAGER, warehouse);
        CurrentUser manager = user("manager@stockline.demo", Role.MANAGER, lyon);
        user("manager.grenoble@stockline.demo", Role.MANAGER, grenoble);
        Map<Long, CurrentUser> sellers = Map.of(
                lyon, user("vendeur@stockline.demo", Role.SELLER, lyon),
                grenoble, user("vendeur.grenoble@stockline.demo", Role.SELLER, grenoble),
                saintEtienne, user("vendeur.saint-etienne@stockline.demo", Role.SELLER, saintEtienne));

        // The order matters: the first products sell the most.
        List<Product> catalog = List.of(
                products.create("ABR-125-10", "Disque à tronçonner 125 mm", "Abrasifs", 245, "EUR", 60),
                products.create("VIS-5060-200", "Vis à bois 5 x 60 mm, boîte de 200", "Visserie", 1190, "EUR", 40),
                products.create("CHE-0840-100", "Cheville 8 x 40 mm, boîte de 100", "Fixation", 850, "EUR", 40),
                products.create("EPI-GANT-09", "Gants de manutention, taille 9", "Protection", 420, "EUR", 40),
                products.create("FOR-SDS-08160", "Foret SDS-plus 8 x 160 mm", "Outillage", 630, "EUR", 30),
                products.create("ELE-DIS-C16", "Disjoncteur 16 A courbe C", "Électricité", 960, "EUR", 25),
                products.create("TRA-6205-2RS", "Roulement à billes 6205-2RS", "Transmission", 790, "EUR", 25),
                products.create("TRA-SPA-1250", "Courroie trapézoïdale SPA 1250", "Transmission", 1480, "EUR", 15));

        LocalDate today = LocalDate.now(zone);
        LocalDate lastMonday = Period.lastWeek(today).start();
        Product screws = catalog.get(1);
        Product belt = catalog.get(7);
        LocalDate stockoutStart = lastMonday.plusDays(1);
        LocalDate stockoutEnd = stockoutStart.plusDays(3);

        LocalDate first = today.minusDays(DAYS);
        for (Product product : catalog) {
            move(product, warehouse, "PURCHASE_RECEIPT", 600, at(first, 7), null, null, admin.id(), "Stock initial");
        }
        for (LocalDate day = first; day.isBefore(today); day = day.plusDays(1)) {
            for (Long store : List.of(lyon, grenoble, saintEtienne)) {
                boolean stockout = !day.isBefore(stockoutStart) && day.isBefore(stockoutEnd);
                for (Product product : catalog) {
                    long quantity = quantity(product, store);
                    if (product == screws && day.equals(stockoutStart) && quantity > 0) {
                        move(product, store, "LOSS", -quantity, at(day, 7), null, null, admin.id(),
                                "Boîtes détrempées, dégât des eaux");
                    } else if (quantity < 40 && !(product == screws && stockout)) {
                        move(product, store, "PURCHASE_RECEIPT", 120, at(day, 7), null, null, admin.id(),
                                "Réapprovisionnement");
                    }
                }
                // Closed on Sunday.
                for (int hour = 9; hour <= 17 && day.getDayOfWeek() != DayOfWeek.SUNDAY; hour += 2) {
                    sell(catalog, store, sellers.get(store).id(), at(day, hour));
                }
            }
        }

        // A workshop buys every belt left in Lyon: the part must now come from another store.
        LocalDate lastOpenDay = today.minusDays(today.getDayOfWeek() == DayOfWeek.MONDAY ? 2 : 1);
        record(List.of(new Line(belt, quantity(belt, lyon))), lyon, sellers.get(lyon).id(), at(lastOpenDay, 18));

        transfers.request(manager, warehouse, lyon, Map.of(screws.getId(), 60L, catalog.get(2).getId(), 40L));
        var approved = transfers.request(manager, warehouse, lyon, Map.of(catalog.get(5).getId(), 30L));
        transfers.approve(warehouseManager, approved.id());

        Long supplier = purchasing.createSupplier("Fournitures Industrielles du Rhône", "commandes@fournisseur.example").getId();
        var order = purchasing.create(warehouseManager, supplier, warehouse, Map.of(
                catalog.get(0).getId(), new PurchaseOrderLine(200, 140),
                screws.getId(), new PurchaseOrderLine(300, 760)));
        purchasing.send(warehouseManager, order.id());

        for (Long location : new Long[]{null, warehouse, lyon, grenoble, saintEtienne}) {
            reports.generate(Period.lastWeek(today), location);
            reports.generate(Period.lastWeek(today).previous(), location);
            reports.generate(Period.lastMonth(today), location);
        }
    }

    private record Line(Product product, long quantity) {
    }

    private CurrentUser user(String email, Role role, Long locationId) {
        return CurrentUser.of(users.create(email, PASSWORD, role, locationId));
    }

    private OffsetDateTime at(LocalDate day, int hour) {
        return day.atTime(hour, 0).atZone(zone).toOffsetDateTime();
    }

    private void sell(List<Product> catalog, Long store, Long sellerId, OffsetDateTime time) {
        List<Product> basket = new ArrayList<>();
        for (int i = 0; i < catalog.size(); i++) {
            if (random.nextInt(catalog.size() + 3) > i) {
                basket.add(catalog.get(i));
            }
        }
        List<Line> lines = basket.stream()
                .map(p -> new Line(p, Math.min(1 + random.nextInt(3), quantity(p, store))))
                .filter(l -> l.quantity() > 0).toList();
        if (!lines.isEmpty()) {
            record(lines, store, sellerId, time);
        }
    }

    private void record(List<Line> lines, Long store, Long sellerId, OffsetDateTime time) {
        long total = lines.stream().mapToLong(l -> l.quantity() * l.product().getUnitPriceMinor()).sum();
        Long saleId = jdbc.queryForObject("""
                insert into sale (location_id, seller_id, total_minor, idempotency_key, created_at)
                values (?, ?, ?, ?, ?) returning id
                """, Long.class, store, sellerId, total, "demo-" + store + "-" + time, time);
        for (Line line : lines) {
            jdbc.update("insert into sale_line (sale_id, product_id, quantity, unit_price_minor) values (?, ?, ?, ?)",
                    saleId, line.product().getId(), line.quantity(), line.product().getUnitPriceMinor());
            move(line.product(), store, "SALE", -line.quantity(), time, "SALE", saleId, sellerId, null);
        }
    }

    private long quantity(Product product, Long location) {
        return jdbc.queryForObject("""
                select coalesce(sum(quantity), 0) from stock_level where product_id = ? and location_id = ?
                """, Long.class, product.getId(), location);
    }

    /** Written in SQL only because these movements are in the past; the rules are the same as InventoryService. */
    private void move(Product product, Long location, String type, long delta, OffsetDateTime time,
                      String referenceType, Long referenceId, Long actor, String note) {
        jdbc.update("""
                insert into stock_level (product_id, location_id, quantity) values (?, ?, 0) on conflict do nothing
                """, product.getId(), location);
        jdbc.update("""
                update stock_level set quantity = quantity + ?, version = version + 1
                where product_id = ? and location_id = ?
                """, delta, product.getId(), location);
        jdbc.update("""
                insert into stock_movement (product_id, location_id, type, quantity_delta, reference_type,
                                            reference_id, occurred_at, actor_id, note)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, product.getId(), location, type, delta, referenceType, referenceId, time, actor, note);
    }
}

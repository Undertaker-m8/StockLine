package com.stockline.reporting.service;

import com.stockline.reporting.domain.PeriodType;
import com.stockline.reporting.domain.Report;
import com.stockline.reporting.domain.ReportPayload;
import com.stockline.security.domain.AppUser;
import com.stockline.security.domain.Role;
import com.stockline.security.repository.AppUserRepository;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.List;

/** Company reports go to ADMINs, location reports to the MANAGERs of that location. */
@Component
public class ReportMailer {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final JavaMailSender mail;
    private final AppUserRepository users;
    private final ReportProperties properties;

    ReportMailer(JavaMailSender mail, AppUserRepository users, ReportProperties properties) {
        this.mail = mail;
        this.users = users;
        this.properties = properties;
    }

    public void send(Report report, String locationName) {
        List<AppUser> recipients = report.locationId() == null
                ? users.findByRoleAndActiveTrue(Role.ADMIN)
                : users.findByRoleAndLocationIdAndActiveTrue(Role.MANAGER, report.locationId());
        for (AppUser recipient : recipients) {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(properties.mailFrom());
            message.setTo(recipient.getEmail());
            message.setSubject(subject(report, locationName));
            message.setText(body(report.payload()));
            mail.send(message);
        }
    }

    private static String subject(Report report, String locationName) {
        String type = report.periodType() == PeriodType.WEEK ? "hebdomadaire" : "mensuel";
        return "StockLine : rapport %s, %s (%s au %s)".formatted(type, locationName,
                DAY.format(report.payload().periodStart()), DAY.format(report.payload().periodEnd()));
    }

    static String body(ReportPayload payload) {
        StringBuilder text = new StringBuilder("PRODUITS PHARES\n");
        if (payload.topProducts().isEmpty()) {
            text.append("Aucune vente sur la période.\n");
        }
        int rank = 1;
        for (ReportPayload.TopProduct p : payload.topProducts()) {
            text.append("%d. %s : %d vendus, %s%n".formatted(rank++, p.name(), p.qty(),
                    money(p.revenueMinor(), p.currency())));
        }
        if (!payload.previousTopEvolution().isEmpty()) {
            text.append("\nÉVOLUTION DES PHARES DE LA PÉRIODE PRÉCÉDENTE\n");
            for (ReportPayload.Evolution e : payload.previousTopEvolution()) {
                text.append("- %s : %d -> %d (%+d %%)".formatted(e.name(), e.prevQty(), e.currentQty(), e.changePct()));
                if (e.probablyDueToStockout()) {
                    text.append(", baisse probablement liée à une rupture de %d %s"
                            .formatted(e.stockoutDays(), e.stockoutDays() > 1 ? "jours" : "jour"));
                }
                text.append('\n');
            }
        }
        if (!payload.newEntrants().isEmpty()) {
            text.append("\nNOUVEAUX ENTRANTS\n");
            payload.newEntrants().forEach(p -> text.append("- %s (%d vendus)%n".formatted(p.name(), p.qty())));
        }
        if (!payload.lowStock().isEmpty()) {
            text.append("\nSTOCK BAS\n");
            payload.lowStock().forEach(s -> text.append("- %s, %s : %d (seuil %d)%n".formatted(
                    s.name(), s.location(), s.quantity(), s.threshold())));
        }
        return text.toString();
    }

    private static String money(long minor, String currency) {
        int decimals = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
        return BigDecimal.valueOf(minor, decimals).toPlainString() + " " + currency;
    }
}

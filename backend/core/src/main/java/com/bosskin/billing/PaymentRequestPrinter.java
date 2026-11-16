package com.bosskin.billing;

import com.bosskin.i18n.AppText;
import com.bosskin.print.PrintAssets;
import com.bosskin.print.PrintFormat;
import com.bosskin.print.PrintPdf;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Span;
import com.bosskin.print.PrintPage.Total;
import com.bosskin.print.PrintPage.Width;
import com.bosskin.print.VnMoneyWords;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

import static com.bosskin.print.PrintPage.line;

/**
 * Trang in đề nghị thanh toán (A4, tiếng Việt), dựng bằng khung in chung {@link PrintPage} — khung lo bố cục, CSS và thoát ký tự HTML
 * (MỌI dữ liệu động do người nhập đều qua khung); lớp này chỉ chọn nội dung. Chữ tĩnh lấy từ messages-core.
 */
@Component
public class PaymentRequestPrinter {

    private static final Locale VI = AppText.localeOf(null);

    @Value("${app.billing.issuer-name:BossKin}")
    private String issuerName;
    @Value("${app.billing.issuer-tax-code:}")
    private String issuerTaxCode;
    @Value("${app.billing.issuer-address:}")
    private String issuerAddress;
    @Value("${app.trial.contact-phone:0865 854 002}")
    private String phone;
    @Value("${app.billing.website:bosskin.io.vn}")
    private String website;
    /** Thông tin nhận tiền (chủ tài khoản, số tài khoản, ngân hàng…) — trống thì không in mục này. */
    @Value("${app.billing.payment-info:}")
    private String paymentInfo;

    public String render(PaymentRequest r) { return page(r).render(); }

    public byte[] renderPdf(PaymentRequest r) { return PrintPdf.render(page(r)); }

    private PrintPage page(PaymentRequest r) {
        String title = t("billing.print.title");
        String number = r.getNumber() != null ? r.getNumber() : null;
        PrintPage page = PrintPage.create(VI, title + (number == null ? "" : " " + number))
            .logo(PrintAssets.logoDataUri())
            .title(title)
            .subtitle(t("billing.print.subtitle"))
            .meta(line(t("billing.print.number") + ": ", number != null ? Span.b(number) : new Span(t("billing.print.draft"), true, true)))
            .meta(line(t("billing.print.date") + ": " + PrintFormat.date(r.getIssueDate())));
        if (r.getDueDate() != null) page.meta(line(t("billing.print.due") + ": " + PrintFormat.date(r.getDueDate())));
        if (r.getStatus() == PaymentRequest.Status.CANCELLED) page.stamp(t("billing.print.cancelled"));

        page.section(t("billing.print.issuer"));
        List<List<Span>> issuer = new java.util.ArrayList<>();
        issuer.add(line(Span.b(issuerName)));
        if (!issuerTaxCode.isBlank()) issuer.add(line(t("billing.print.taxcode") + ": " + issuerTaxCode));
        if (!issuerAddress.isBlank()) issuer.add(line(t("billing.print.address") + ": " + issuerAddress));
        issuer.add(line(phone + " · " + website));
        page.block(BlockStyle.NORMAL, lines(issuer));

        page.section(t("billing.print.customer"));
        List<List<Span>> customer = new java.util.ArrayList<>();
        customer.add(line(Span.b(r.getCustomerName())));
        if (notBlank(r.getCustomerTaxCode())) customer.add(line(t("billing.print.taxcode") + ": " + r.getCustomerTaxCode()));
        if (notBlank(r.getCustomerAddress())) customer.add(line(t("billing.print.address") + ": " + r.getCustomerAddress()));
        if (r.getPeriodFrom() != null && r.getPeriodTo() != null) {
            customer.add(line(t("billing.print.period") + ": "
                + AppText.msgIn(VI, "billing.print.period.range", PrintFormat.date(r.getPeriodFrom()), PrintFormat.date(r.getPeriodTo()))));
        }
        page.block(BlockStyle.NORMAL, lines(customer));

        PrintPage.Table items = new PrintPage.Table()
            .col(t("billing.print.col.no"), Width.NARROW, Align.CENTER)
            .col(t("billing.print.col.name"), Width.AUTO, Align.LEFT)
            .col(t("billing.print.col.seats"), Width.MEDIUM, Align.CENTER)
            .col(t("billing.print.col.price"), Width.WIDE, Align.RIGHT)
            .col(t("billing.print.col.months"), Width.MEDIUM, Align.CENTER)
            .col(t("billing.print.col.amount"), Width.WIDE, Align.RIGHT);
        for (PaymentRequestLine l : r.getLines()) {
            items.row(Cell.of(l.getLineNo()), Cell.of(l.getName()), Cell.of(l.getSeats()),
                Cell.of(PrintFormat.integer(VI, l.getUnitPrice())), Cell.of(l.getMonths()), Cell.b(PrintFormat.integer(VI, l.getAmount())));
        }
        page.table(items);

        page.totals(List.of(
            Total.of(t("billing.print.subtotal"), PrintFormat.integer(VI, r.getSubtotal())),
            Total.of(AppText.msgIn(VI, "billing.print.tax", String.valueOf(r.getTaxPercent())), PrintFormat.integer(VI, r.getTaxAmount())),
            Total.grand(t("billing.print.total"), PrintFormat.integer(VI, r.getTotal()))));
        page.words(t("billing.print.words"), VnMoneyWords.of(r.getTotal()));

        if (r.getStatus() == PaymentRequest.Status.PAID && r.getPaidAt() != null) {
            page.block(BlockStyle.PAID, line(AppText.msgIn(VI, "billing.print.paid", PrintFormat.date(r.getPaidAt()))));
        }
        if (notBlank(r.getEinvoiceNo())) page.block(BlockStyle.NORMAL, line(t("billing.print.einvoice") + ": " + r.getEinvoiceNo()));
        if (notBlank(r.getNote())) page.block(BlockStyle.NORMAL, line(t("billing.print.note") + ": " + r.getNote()));
        if (!paymentInfo.isBlank() && r.getStatus() != PaymentRequest.Status.PAID) {
            page.section(t("billing.print.payment")).block(BlockStyle.PRE, line(paymentInfo));
        }
        return page.footer(AppText.msgIn(VI, "billing.print.footer", phone, website));
    }

    @SuppressWarnings("unchecked")
    private static List<Span>[] lines(List<List<Span>> l) { return l.toArray(new List[0]); }

    private static String t(String key) { return AppText.msgIn(VI, key); }
    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
}

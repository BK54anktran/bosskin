package com.bosskin.billing;

import com.bosskin.i18n.AppText;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;

/**
 * Trang in đề nghị thanh toán (HTML một trang A4, tiếng Việt): web tải về rồi mở và In / Lưu PDF — không cần thư viện PDF.
 * MỌI dữ liệu động đều qua {@link HtmlUtils#htmlEscape} (tên khách, ghi chú… do người nhập); chữ tĩnh lấy từ messages-core.
 */
@Component
public class PaymentRequestPrinter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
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

    private volatile String logoData;

    public String render(PaymentRequest r) {
        NumberFormat money = NumberFormat.getIntegerInstance(VI);
        StringBuilder rows = new StringBuilder();
        for (PaymentRequestLine l : r.getLines()) {
            rows.append("<tr><td class=\"c\">").append(l.getLineNo()).append("</td><td>").append(e(l.getName()))
                .append("</td><td class=\"c\">").append(l.getSeats()).append("</td><td class=\"r\">").append(money.format(l.getUnitPrice()))
                .append("</td><td class=\"c\">").append(l.getMonths()).append("</td><td class=\"r\"><b>").append(money.format(l.getAmount()))
                .append("</b></td></tr>");
        }
        String number = r.getNumber() != null ? e(r.getNumber()) : "<i>" + e(t("billing.print.draft")) + "</i>";
        StringBuilder h = new StringBuilder(4096);
        h.append("<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            .append("<title>").append(e(t("billing.print.title"))).append(' ').append(r.getNumber() == null ? "" : e(r.getNumber())).append("</title><style>")
            .append(CSS).append("</style></head><body><div class=\"page\">");
        h.append("<button class=\"printbtn\" onclick=\"window.print()\">").append(e(t("billing.print.button"))).append("</button>");
        h.append("<div class=\"top\">").append(logoTag()).append("<div class=\"t\"><h1>").append(e(t("billing.print.title"))).append("</h1><p>")
            .append(e(t("billing.print.subtitle"))).append("</p></div><div class=\"no\">")
            .append(e(t("billing.print.number"))).append(": <b>").append(number).append("</b><br>")
            .append(e(t("billing.print.date"))).append(": ").append(date(r.getIssueDate()));
        if (r.getDueDate() != null) h.append("<br>").append(e(t("billing.print.due"))).append(": ").append(date(r.getDueDate()));
        h.append("</div></div>");
        if (r.getStatus() == PaymentRequest.Status.CANCELLED) h.append("<div class=\"stamp\">").append(e(t("billing.print.cancelled"))).append("</div>");

        h.append("<h2>").append(e(t("billing.print.issuer"))).append("</h2><div class=\"kv\"><b>").append(e(issuerName)).append("</b>");
        if (!issuerTaxCode.isBlank()) h.append("<br>").append(e(t("billing.print.taxcode"))).append(": ").append(e(issuerTaxCode));
        if (!issuerAddress.isBlank()) h.append("<br>").append(e(t("billing.print.address"))).append(": ").append(e(issuerAddress));
        h.append("<br>").append(e(phone)).append(" · ").append(e(website)).append("</div>");

        h.append("<h2>").append(e(t("billing.print.customer"))).append("</h2><div class=\"kv\"><b>").append(e(r.getCustomerName())).append("</b>");
        if (notBlank(r.getCustomerTaxCode())) h.append("<br>").append(e(t("billing.print.taxcode"))).append(": ").append(e(r.getCustomerTaxCode()));
        if (notBlank(r.getCustomerAddress())) h.append("<br>").append(e(t("billing.print.address"))).append(": ").append(e(r.getCustomerAddress()));
        if (r.getPeriodFrom() != null && r.getPeriodTo() != null) {
            h.append("<br>").append(e(t("billing.print.period"))).append(": ")
                .append(e(AppText.msgIn(VI, "billing.print.period.range", DATE.format(r.getPeriodFrom()), DATE.format(r.getPeriodTo()))));
        }
        h.append("</div>");

        h.append("<table class=\"items\"><tr><th class=\"w1\">").append(e(t("billing.print.col.no"))).append("</th><th>")
            .append(e(t("billing.print.col.name"))).append("</th><th class=\"w2\">").append(e(t("billing.print.col.seats")))
            .append("</th><th class=\"w3\">").append(e(t("billing.print.col.price"))).append("</th><th class=\"w2\">")
            .append(e(t("billing.print.col.months"))).append("</th><th class=\"w3\">").append(e(t("billing.print.col.amount")))
            .append("</th></tr>").append(rows).append("</table>");

        h.append("<table class=\"tot\"><tr><td>").append(e(t("billing.print.subtotal"))).append("</td><td class=\"r\">").append(money.format(r.getSubtotal()))
            .append("</td></tr><tr><td>").append(e(AppText.msgIn(VI, "billing.print.tax", String.valueOf(r.getTaxPercent())))).append("</td><td class=\"r\">")
            .append(money.format(r.getTaxAmount())).append("</td></tr><tr class=\"grand\"><td>").append(e(t("billing.print.total")))
            .append("</td><td class=\"r\">").append(money.format(r.getTotal())).append("</td></tr></table>");
        h.append("<div class=\"words\">").append(e(t("billing.print.words"))).append(": <b>").append(e(VnMoneyWords.of(r.getTotal()))).append("</b></div>");

        if (r.getStatus() == PaymentRequest.Status.PAID && r.getPaidAt() != null) {
            h.append("<div class=\"kv paid\">").append(e(AppText.msgIn(VI, "billing.print.paid", DATE.format(r.getPaidAt())))).append("</div>");
        }
        if (notBlank(r.getEinvoiceNo())) h.append("<div class=\"kv\">").append(e(t("billing.print.einvoice"))).append(": ").append(e(r.getEinvoiceNo())).append("</div>");
        if (notBlank(r.getNote())) h.append("<div class=\"kv\">").append(e(t("billing.print.note"))).append(": ").append(e(r.getNote())).append("</div>");
        if (!paymentInfo.isBlank() && r.getStatus() != PaymentRequest.Status.PAID) {
            h.append("<h2>").append(e(t("billing.print.payment"))).append("</h2><div class=\"kv pre\">").append(e(paymentInfo)).append("</div>");
        }
        h.append("<div class=\"foot\"><span>").append(e(AppText.msgIn(VI, "billing.print.footer", phone, website))).append("</span></div>");
        h.append("</div></body></html>");
        return h.toString();
    }

    private static String t(String key) { return AppText.msgIn(VI, key); }
    private static String e(String s) { return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8"); }
    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static String date(LocalDate d) { return d == null ? "" : DATE.format(d); }

    private String logoTag() {
        String data = logoData;
        if (data == null) {
            try (InputStream in = PaymentRequestPrinter.class.getResourceAsStream("/billing/logo.png")) {
                data = in == null ? "" : "data:image/png;base64," + Base64.getEncoder().encodeToString(in.readAllBytes());
            } catch (IOException ex) {
                data = "";
            }
            logoData = data;
        }
        return data.isEmpty() ? "" : "<img class=\"logo\" src=\"" + data + "\" alt=\"\">";
    }

    private static final String CSS = "@page{size:A4;margin:0}*{box-sizing:border-box;-webkit-print-color-adjust:exact;print-color-adjust:exact}body{margin:0;background:#e8ecf2;font:13px/1.5 'Be Vietnam Pro',Arial,Helvetica,sans-serif;color:#0f172a}"
        + ".page{width:210mm;min-height:297mm;margin:8mm auto;background:#fff;padding:14mm;position:relative;display:flex;flex-direction:column}"
        + ".printbtn{position:absolute;right:10mm;top:6mm;padding:6px 12px;border:1px solid #1e3a8a;background:#1e3a8a;color:#fff;border-radius:6px;cursor:pointer}"
        + ".top{display:flex;gap:12px;align-items:center;border-bottom:2px solid #0f172a;padding-bottom:8px;margin-top:6mm}.logo{width:54px;height:54px;object-fit:contain}"
        + ".t{flex:1}h1{margin:0;font-size:22px}.t p{margin:2px 0 0;color:#475569;font-size:12px}.no{text-align:right;line-height:1.7}"
        + "h2{margin:14px 0 6px;padding:5px 10px;background:#17306b;color:#fff;border-radius:6px;font-size:13px}.kv{padding:0 4px;line-height:1.7}.pre{white-space:pre-line}"
        + ".items{width:100%;border-collapse:collapse;margin-top:12px}.items th,.items td{border:1px solid #94a3b8;padding:6px 8px}.items th{background:#e8effd;font-size:12px}"
        + ".w1{width:11mm}.w2{width:20mm}.w3{width:34mm}.c{text-align:center}.r{text-align:right}"
        + ".tot{margin:10px 0 0 auto;width:96mm;border-collapse:collapse}.tot td{padding:5px 8px;border-bottom:1px solid #cbd5e1}.grand td{font-weight:700;background:#f1f5f9;font-size:14px}"
        + ".words{margin-top:10px;padding:0 4px}.paid{color:#047857;font-weight:600;margin-top:8px}.stamp{position:absolute;right:20mm;top:60mm;border:3px solid #b91c1c;color:#b91c1c;padding:6px 18px;font-size:22px;font-weight:700;transform:rotate(-12deg);opacity:.85}"
        + ".foot{margin-top:auto;padding-top:18mm}.foot span{display:block;color:#475569;font-size:12px;border-top:1px solid #cbd5e1;padding-top:6px}"
        + "@media print{body{background:#fff}.page{margin:0;width:auto;min-height:295mm;padding:14mm}.printbtn{display:none}}";
}

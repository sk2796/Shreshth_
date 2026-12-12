package com.shreshth.erp.sales.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.sales.entity.SalesInvoice;
import com.shreshth.erp.sales.entity.SalesInvoiceLine;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

/**
 * Generates GST-compliant Indian Tax Invoice PDFs using OpenPDF.
 */
@Service
public class SalesInvoicePdfService {

    private final SalesInvoiceService invoiceService;
    private final TenantRepository tenantRepository;

    public SalesInvoicePdfService(SalesInvoiceService invoiceService, TenantRepository tenantRepository) {
        this.invoiceService = invoiceService;
        this.tenantRepository = tenantRepository;
    }

    @Transactional(readOnly = true)
    public byte[] renderTaxInvoicePdf(UUID invoiceId) {
        SalesInvoice inv = invoiceService.getEntity(invoiceId);
        Tenant tenant = tenantRepository.findById(inv.getTenantId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 32, 32, 32, 32);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15);
            Font subTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 9);

            Paragraph header = new Paragraph("TAX INVOICE (ORIGINAL FOR RECIPIENT)", titleFont);
            header.setAlignment(Element.ALIGN_CENTER);
            doc.add(header);
            doc.add(new Paragraph(" "));

            PdfPTable partyTable = new PdfPTable(2);
            partyTable.setWidthPercentage(100);
            partyTable.setWidths(new float[]{1.2f, 1f});

            String sellerInfo = tenant.getName() + "\n"
                    + (tenant.getAddress() != null ? tenant.getAddress() + "\n" : "")
                    + "GSTIN: " + safe(tenant.getGstin()) + " | State Code: " + safe(tenant.getStateCode()) + "\n"
                    + "Phone: " + safe(tenant.getPhone());
            partyTable.addCell(borderedCell("Supplier:\n" + sellerInfo, normalFont));

            String metaInfo = "Invoice No: " + inv.getInvoiceNo() + "\n"
                    + "Invoice Date: " + inv.getInvoiceDate() + "\n"
                    + "Due Date: " + inv.getDueDate() + "\n"
                    + "Supply Type: " + (inv.isInterState() ? "Inter-State (IGST)" : "Intra-State (CGST + SGST)") + "\n"
                    + "Place of Supply: " + safe(inv.getPlaceOfSupply());
            partyTable.addCell(borderedCell(metaInfo, normalFont));

            String buyerInfo = inv.getCustomer().getName() + " (" + inv.getCustomer().getCode() + ")\n"
                    + (inv.getCustomer().getBillingAddress() != null ? inv.getCustomer().getBillingAddress() + "\n" : "")
                    + "GSTIN: " + safe(inv.getCustomer().getGstin()) + " | State Code: " + safe(inv.getCustomer().getStateCode());
            PdfPCell buyerCell = borderedCell("Bill To:\n" + buyerInfo, normalFont);
            buyerCell.setColspan(2);
            partyTable.addCell(buyerCell);
            doc.add(partyTable);
            doc.add(new Paragraph(" "));

            PdfPTable items = new PdfPTable(9);
            items.setWidthPercentage(100);
            items.setWidths(new float[]{2.2f, 0.9f, 1.1f, 0.7f, 0.9f, 0.9f, 1.1f, 1.2f, 1.2f});
            addHeaderRow(items, boldFont,
                    "SKU & Description", "HSN", "Batch", "Packs", "Wt (kg)", "Rate", "Taxable", "GST (₹)", "Total (₹)");

            for (SalesInvoiceLine line : inv.getLines()) {
                items.addCell(borderedCell(line.getSku().getCode() + " - " + line.getSku().getName(), normalFont));
                items.addCell(borderedCell(safe(line.getHsnCode()), normalFont));
                items.addCell(borderedCell(safe(line.getBatchNumber()), normalFont));
                items.addCell(rightCell(String.valueOf(line.getPacks()), normalFont));
                items.addCell(rightCell(line.getWeightKg().toPlainString(), normalFont));
                items.addCell(rightCell(line.getUnitRate().toPlainString(), normalFont));
                items.addCell(rightCell(line.getTaxableAmount().toPlainString(), normalFont));
                String gstStr = line.getCgstAmount().add(line.getSgstAmount()).add(line.getIgstAmount()).toPlainString();
                items.addCell(rightCell(gstStr, normalFont));
                items.addCell(rightCell(line.getLineTotal().toPlainString(), normalFont));
            }
            doc.add(items);
            doc.add(new Paragraph(" "));

            PdfPTable totals = new PdfPTable(2);
            totals.setWidthPercentage(45);
            totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
            addTotalRow(totals, "Subtotal", inv.getSubtotal().toPlainString(), normalFont);
            addTotalRow(totals, "Discount", inv.getDiscountAmount().toPlainString(), normalFont);
            addTotalRow(totals, "Taxable Value", inv.getTaxableAmount().toPlainString(), normalFont);
            addTotalRow(totals, "CGST", inv.getCgstAmount().toPlainString(), normalFont);
            addTotalRow(totals, "SGST", inv.getSgstAmount().toPlainString(), normalFont);
            addTotalRow(totals, "IGST", inv.getIgstAmount().toPlainString(), normalFont);
            addTotalRow(totals, "Grand Total (INR)", inv.getTotalAmount().toPlainString(), subTitleFont);
            doc.add(totals);

            doc.add(new Paragraph("\nFor " + tenant.getName() + " — Authorized Signatory", boldFont));
            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate GST invoice PDF", ex);
        }
    }

    private static void addHeaderRow(PdfPTable table, Font font, String... headers) {
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, font));
            cell.setBackgroundColor(new Color(238, 242, 246));
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private static PdfPCell borderedCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(5);
        return cell;
    }

    private static PdfPCell rightCell(String text, Font font) {
        PdfPCell cell = borderedCell(text, font);
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return cell;
    }

    private static void addTotalRow(PdfPTable table, String label, String val, Font font) {
        table.addCell(borderedCell(label, font));
        table.addCell(rightCell(val, font));
    }

    private static String safe(String s) {
        return s != null && !s.isBlank() ? s : "-";
    }
}

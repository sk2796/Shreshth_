package com.shreshth.erp.importexport;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BulkImportServiceTest {

    @Test
    void splitsQuotedCsvLinesAccurately() {
        var cols = BulkImportService.splitCsvLine("CUST-01,\"Shreshth, Agro Mills\",WHOLESALE,9826011111");
        assertThat(cols).containsExactly("CUST-01", "Shreshth, Agro Mills", "WHOLESALE", "9826011111");
    }

    @Test
    void generatesValidXlsxAndCsvBytes() {
        byte[] xlsx = TabularExportService.toXlsx("Test", java.util.List.of("Code", "Name"),
                java.util.List.of(java.util.List.of("A1", "Wheat")));
        assertThat(xlsx.length).isGreaterThan(100);
        // XLSX files are ZIP archives starting with PK
        assertThat(xlsx[0]).isEqualTo((byte) 'P');
        assertThat(xlsx[1]).isEqualTo((byte) 'K');

        byte[] csv = TabularExportService.toCsv(java.util.List.of("Code", "Name"),
                java.util.List.of(java.util.List.of("A1", "Wheat, MP")));
        assertThat(new String(csv)).contains("\"Wheat, MP\"");
    }
}

package com.pentefino.audit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * sanitizeFilename nunca deve deixar um valor vindo do cliente virar um caminho de arquivo
 * (path traversal), estourar a coluna do banco, ou carregar bytes de controle.
 */
class AuditServiceFilenameTest {

    @Test
    void stripsDirectoryComponentsFromUnixStylePaths() {
        assertThat(AuditService.sanitizeFilename("../../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
    }

    @Test
    void stripsDirectoryComponentsFromWindowsStylePaths() {
        assertThat(AuditService.sanitizeFilename("..\\..\\windows\\system32\\evil.pdf")).doesNotContain("\\");
    }

    @Test
    void fallsBackToADefaultForBlankOrDotOnlyNames() {
        assertThat(AuditService.sanitizeFilename("")).isEqualTo("documento.pdf");
        assertThat(AuditService.sanitizeFilename("   ")).isEqualTo("documento.pdf");
        assertThat(AuditService.sanitizeFilename(null)).isEqualTo("documento.pdf");
    }

    @Test
    void truncatesNamesLongerThanTheColumnLimit() {
        var huge = "a".repeat(400) + ".pdf";
        assertThat(AuditService.sanitizeFilename(huge)).hasSizeLessThanOrEqualTo(255);
    }

    @Test
    void preservesAnOrdinaryFilenameUnchanged() {
        assertThat(AuditService.sanitizeFilename("contrato de aluguel.pdf")).isEqualTo("contrato de aluguel.pdf");
    }
}

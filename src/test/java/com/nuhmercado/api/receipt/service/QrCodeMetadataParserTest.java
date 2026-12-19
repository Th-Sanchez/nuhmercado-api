package com.nuhmercado.api.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QrCodeMetadataParserTest {

    private final QrCodeMetadataParser parser = new QrCodeMetadataParser();

    @Test
    void shouldExtractAccessKeyAndCnpjFromNfceUrl() {
        String key = "35261212345678000195650010000012341000012345";
        String url = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="
                + key + "|2|1|1|ABCDEF";

        QrCodeMetadata result = parser.parse(url, null);

        assertThat(result.accessKey()).isEqualTo(key);
        assertThat(result.cnpj()).isEqualTo("12345678000195");
    }

    @Test
    void shouldExtractTimestampAndTotalFromSatQrCode() {
        String key = "35261298765432000110590001234560001231234567";
        String satPayload = key + "|20261218143000|127.45||ASSINATURA";

        QrCodeMetadata result = parser.parse(satPayload, null);

        assertThat(result.accessKey()).isEqualTo(key);
        assertThat(result.cnpj()).isEqualTo("98765432000110");
        assertThat(result.purchasedAt()).isNotNull();
        assertThat(result.totalAmount()).isEqualByComparingTo("127.45");
    }

    @Test
    void shouldReturnEmptyMetadataWhenInvalidInput() {
        QrCodeMetadata result = parser.parse("nao-e-um-qrcode-fiscal", "123");

        assertThat(result.hasAccessKey()).isFalse();
        assertThat(result.cnpj()).isNull();
    }
}

package com.nuhmercado.api.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class UnitConversionServiceTest {

    private final UnitConversionService service = new UnitConversionService();

    @Test
    void shouldConvertGramsToKilograms() {
        String unit = service.normalizePackageUnit("G");
        BigDecimal result = service.toBaseQuantity(new BigDecimal("500"), unit, BaseUnit.KG);

        assertThat(unit).isEqualTo("g");
        assertThat(result).isEqualByComparingTo("0.5000");
    }

    @Test
    void shouldConvertMillilitersToLiters() {
        String unit = service.normalizePackageUnit("ml");
        BigDecimal result = service.toBaseQuantity(new BigDecimal("200"), unit, BaseUnit.L);

        assertThat(result).isEqualByComparingTo("0.2000");
    }

    @Test
    void shouldKeepUnitsAsUnits() {
        String unit = service.normalizePackageUnit("und");
        BigDecimal result = service.toBaseQuantity(new BigDecimal("12"), unit, BaseUnit.UN);

        assertThat(unit).isEqualTo("un");
        assertThat(result).isEqualByComparingTo("12.0000");
    }

    @Test
    void shouldRejectIncompatibleUnit() {
        assertThatThrownBy(() -> service.toBaseQuantity(new BigDecimal("500"), "ml", BaseUnit.KG))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectUnknownPackageUnit() {
        assertThatThrownBy(() -> service.normalizePackageUnit("pacote"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

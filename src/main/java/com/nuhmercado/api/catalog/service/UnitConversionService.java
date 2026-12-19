package com.nuhmercado.api.catalog.service;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class UnitConversionService {

    private static final BigDecimal THOUSAND = new BigDecimal("1000");

    public String normalizePackageUnit(String rawUnit) {
        if (rawUnit == null || rawUnit.isBlank()) {
            throw new IllegalArgumentException("Unidade da embalagem é obrigatória.");
        }
        return switch (rawUnit.trim().toLowerCase(Locale.ROOT)) {
            case "g", "gr", "grama", "gramas" -> "g";
            case "kg", "kilo", "quilo", "quilos" -> "kg";
            case "ml" -> "ml";
            case "l", "lt", "litro", "litros" -> "L";
            case "un", "und", "unidade", "unidades" -> "un";
            default -> throw new IllegalArgumentException("Unidade da embalagem inválida: " + rawUnit);
        };
    }

    public BigDecimal toBaseQuantity(BigDecimal packageQuantity, String normalizedUnit, BaseUnit baseUnit) {
        if (packageQuantity == null || packageQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantidade da embalagem deve ser maior que zero.");
        }

        BigDecimal result = switch (baseUnit) {
            case KG -> switch (normalizedUnit) {
                case "kg" -> packageQuantity;
                case "g" -> packageQuantity.divide(THOUSAND, 4, RoundingMode.HALF_UP);
                default -> throw incompatible(normalizedUnit, baseUnit);
            };
            case L -> switch (normalizedUnit) {
                case "L" -> packageQuantity;
                case "ml" -> packageQuantity.divide(THOUSAND, 4, RoundingMode.HALF_UP);
                default -> throw incompatible(normalizedUnit, baseUnit);
            };
            case UN -> {
                if (!"un".equals(normalizedUnit)) {
                    throw incompatible(normalizedUnit, baseUnit);
                }
                yield packageQuantity;
            }
        };

        return result.setScale(4, RoundingMode.HALF_UP);
    }

    private IllegalArgumentException incompatible(String packageUnit, BaseUnit baseUnit) {
        return new IllegalArgumentException(
                "Unidade '" + packageUnit + "' é incompatível com a unidade base '" + baseUnit + "'."
        );
    }
}

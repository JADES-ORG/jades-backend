package com.upc.jadesbackend.util;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CalculoFinancieroUtilTest {
    @Test
    void interesCompensatorioContinuaDuranteAtraso() {
        BigDecimal ted = CalculoFinancieroUtil.tasaEfectivaDiaria("EFECTIVA", new BigDecimal("0.24"), "ANUAL", null);
        BigDecimal capital = new BigDecimal("1000.00");
        assertEquals(new BigDecimal("6.59"), CalculoFinancieroUtil.calcularInteresCompensatorio(capital, ted, 11));
        assertEquals(new BigDecimal("9.00"), CalculoFinancieroUtil.calcularInteresCompensatorio(capital, ted, 15));
        assertEquals(new BigDecimal("0.00"), CalculoFinancieroUtil.calcularInteresCompensatorio(capital, ted, 0));
    }

    @Test
    void pagoUnicoDespuesDelVencimientoMantieneCompensatorio() {
        var resultado = CalculoFinancieroUtil.calcularPagoUnico(new BigDecimal("1000.00"),
                LocalDate.of(2026, 9, 15), LocalDate.of(2026, 9, 26), LocalDate.of(2026, 9, 30),
                "EFECTIVA", new BigDecimal("0.24"), "ANUAL", null);
        assertEquals(15L, resultado.diasFinanciamiento());
        assertEquals(new BigDecimal("9.00"), resultado.interesCompensatorio());
    }

    @Test
    void moraYCompensatorioSonConceptosSeparados() {
        BigDecimal ted = CalculoFinancieroUtil.tasaEfectivaDiaria("EFECTIVA", new BigDecimal("0.24"), "ANUAL", null);
        BigDecimal tedMora = CalculoFinancieroUtil.tasaEfectivaDiaria("EFECTIVA", new BigDecimal("0.02"), "MENSUAL", null);
        BigDecimal adicional = CalculoFinancieroUtil.calcularInteresCompensatorio(new BigDecimal("329.53"), ted, 5);
        var mora = CalculoFinancieroUtil.calcularMora(new BigDecimal("347.74"), tedMora, 5);
        assertEquals(new BigDecimal("0.99"), adicional);
        assertEquals(new BigDecimal("1.15"), mora.interesMoratorio());
        assertEquals(new BigDecimal("349.88"), mora.totalExigible().add(adicional));
    }
}

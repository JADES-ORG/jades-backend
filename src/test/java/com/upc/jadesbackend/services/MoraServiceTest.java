package com.upc.jadesbackend.services;

import com.upc.jadesbackend.dtos.ResponseCalculoMoraDTO;
import com.upc.jadesbackend.entities.Credito;
import com.upc.jadesbackend.entities.Cuota;
import com.upc.jadesbackend.entities.Pago;
import com.upc.jadesbackend.entities.Venta;
import com.upc.jadesbackend.repositories.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MoraServiceTest {
    private static final LocalDate COMPRA = LocalDate.of(2026, 10, 1);
    private static final LocalDate VENCE = COMPRA.plusDays(30);
    private PagoRepositorio pagos;
    private MoraService servicio;
    private Cuota cuota;
    private Credito credito;
    private Venta venta;

    @BeforeEach
    void preparar() {
        pagos = mock(PagoRepositorio.class);
        when(pagos.findByIdCuota_Id(1L)).thenReturn(Optional.empty());
        servicio = new MoraService(null, pagos, null, null, null, null);
        venta = new Venta();
        venta.setFechaVenta(COMPRA);
        venta.setModalidadPago("UNICO");
        credito = new Credito();
        credito.setIdVenta(venta);
        credito.setTasaEfectivaDiariaAplicada(bd("0.001"));
        credito.setTasaMoraDiariaAplicada(bd("0.002"));
        cuota = new Cuota();
        cuota.setId(1L);
        cuota.setIdCredito(credito);
        cuota.setFechaVencimiento(VENCE);
        cuota.setAmortizacion(bd("1000.00"));
        cuota.setInteresCuota(bd("30.44"));
        cuota.setImporte(bd("1030.44"));
    }

    @Test
    void pagoPuntualSinMora() {
        verificar(servicio.construirImportePago(cuota, credito, venta, VENCE),
                0, "30.44", "0.00", "1030.44");
    }

    @Test
    void unDiaDeAtraso() {
        verificarAtraso(1, "31.47", "2.06", "1033.53");
    }

    @Test
    void diezDiasDeAtraso() {
        verificarAtraso(10, "40.79", "20.80", "1061.59");
    }

    @Test
    void treintaDiasDeAtraso() {
        verificarAtraso(30, "61.80", "63.65", "1125.45");
    }

    @Test
    void pagoAnticipadoYProyeccionPactada() {
        verificar(servicio.construirImportePago(cuota, credito, venta, COMPRA.plusDays(10)),
                0, "10.05", "0.00", "1010.05");
        verificar(servicio.construirDetalleMora(cuota, credito, venta, COMPRA.plusDays(10)),
                0, "30.44", "0.00", "1030.44");
    }

    @Test
    void metodoFrancesNoCambia() {
        venta.setModalidadPago("MENSUAL");
        verificarAtraso(10, "30.44", "20.80", "1051.24");
    }

    @Test
    void pagoHistoricoNoSeRecalcula() {
        Pago pago = new Pago();
        pago.setFechaPagoEfectivo(VENCE.plusDays(10));
        pago.setHoraPagoEfectivo(LocalTime.NOON);
        pago.setDiasAtraso(10);
        pago.setCapitalPagado(bd("1000.00"));
        pago.setInteresPagado(bd("30.44"));
        pago.setMoraPagada(bd("20.80"));
        pago.setTotalExigible(bd("1051.24"));
        when(pagos.findByIdCuota_Id(1L)).thenReturn(Optional.of(pago));
        ResponseCalculoMoraDTO detalle = servicio.construirDetalleMora(cuota, credito, venta, VENCE.plusDays(30));
        assertTrue(detalle.pagada());
        verificar(detalle, 10, "30.44", "20.80", "1051.24");
    }

    private void verificarAtraso(int dias, String interes, String mora, String total) {
        LocalDate fecha = VENCE.plusDays(dias);
        ResponseCalculoMoraDTO detalle = servicio.construirDetalleMora(cuota, credito, venta, fecha);
        verificar(detalle, dias, interes, mora, total);
        assertEquals(detalle, servicio.construirImportePago(cuota, credito, venta, fecha));
    }

    private void verificar(ResponseCalculoMoraDTO detalle, long dias, String interes, String mora, String total) {
        assertEquals(dias, detalle.diasAtraso());
        assertEquals(bd("1030.44"), detalle.baseMora());
        assertEquals(bd(interes), detalle.interesCompensatorio());
        assertEquals(bd(mora), detalle.interesMoratorio());
        assertEquals(bd(total), detalle.totalExigible());
    }

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }
}

package com.upc.jadesbackend.services;

import com.upc.jadesbackend.dtos.ResponseListadoCorteDTO;
import com.upc.jadesbackend.entities.*;
import com.upc.jadesbackend.repositories.*;
import com.upc.jadesbackend.util.CalendarioCreditoUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class GeneracionCorteService {
    private final ClienteRepositorio clientes;
    private final CondicionCreditoRepositorio condiciones;
    private final CreditoRepositorio creditos;
    private final VentaRepositorio ventas;
    private final CuotaRepositorio cuotas;
    private final ReporteCorteRepositorio reportes;
    private final FacturacionCorteService facturacion;
    private final JsonMapper json;

    public GeneracionCorteService(ClienteRepositorio clientes, CondicionCreditoRepositorio condiciones,
                                  CreditoRepositorio creditos, VentaRepositorio ventas, CuotaRepositorio cuotas,
                                  ReporteCorteRepositorio reportes, FacturacionCorteService facturacion, JsonMapper json) {
        this.clientes = clientes;
        this.condiciones = condiciones;
        this.creditos = creditos;
        this.ventas = ventas;
        this.cuotas = cuotas;
        this.reportes = reportes;
        this.facturacion = facturacion;
        this.json = json;
    }

    @Transactional
    public void generarPendientes(Long idCliente, Long idTienda, LocalDateTime ahora) {
        Cliente cliente = clientes.bloquearPorIdYTienda(idCliente, idTienda).orElse(null);
        if (cliente == null) return;
        CondicionCredito condicion = condiciones.findByIdCliente_Id(idCliente).orElse(null);
        if (condicion == null) return;

        Set<LocalDateTime> candidatos = new TreeSet<>();
        Map<Long, Credito> creditosVenta = new HashMap<>();
        for (Credito credito : creditos.findAllByIdVenta_IdCliente_Id(idCliente)) {
            creditosVenta.put(credito.getIdVenta().getId(), credito);
        }
        for (Venta venta : ventas.findAllByIdCliente_IdOrderByFechaVentaAscHoraVentaAsc(idCliente)) {
            Credito credito = creditosVenta.get(venta.getId());
            if (!"ANULADA".equalsIgnoreCase(venta.getEstadoVenta())) {
                LocalDateTime corte = CalendarioCreditoUtil.corteHistoricoVenta(venta, credito);
                if (corte != null) candidatos.add(corte);
            }
        }
        for (Cuota cuota : cuotas.findAllByIdCredito_IdVenta_IdCliente_IdOrderByFechaVencimientoAsc(idCliente)) {
            if (!"ANULADA".equalsIgnoreCase(cuota.getIdCredito().getIdVenta().getEstadoVenta())) {
                LocalDateTime corte = CalendarioCreditoUtil.corteHistoricoCuota(cuota);
                if (corte != null) candidatos.add(corte);
            }
        }

        YearMonth mes = YearMonth.from(ahora);
        Set<LocalDateTime> existentes = new HashSet<>(reportes.fechasGeneradas(idCliente));
        if (candidatos.stream().noneMatch(f -> YearMonth.from(f).equals(mes))
                && existentes.stream().noneMatch(f -> YearMonth.from(f).equals(mes))
                && !candidatos.isEmpty()) {
            candidatos.add(LocalDateTime.of(CalendarioCreditoUtil.fechaEnMes(mes, condicion.getDiaCorte()), condicion.getHoraCorte()));
        }
        for (LocalDateTime corte : candidatos) {
            if (!corte.isBefore(ahora.truncatedTo(ChronoUnit.SECONDS)) || existentes.contains(corte)) continue;
            ResponseListadoCorteDTO listado = facturacion.construirListadoCorte(cliente, YearMonth.from(corte), corte.toLocalDate(), corte);
            if (listado.compras().isEmpty() && listado.obligaciones().isEmpty() && listado.pagosRegistrados().isEmpty()) continue;
            ReporteCorte reporte = new ReporteCorte();
            reporte.setIdCliente(cliente);
            reporte.setFechaCorte(corte);
            reporte.setListado(json.writeValueAsString(listado));
            reporte.setFechaGeneracion(LocalDateTime.now(FacturacionCorteService.ZONA_PERU).truncatedTo(ChronoUnit.SECONDS));
            reportes.save(reporte);
        }
    }
}

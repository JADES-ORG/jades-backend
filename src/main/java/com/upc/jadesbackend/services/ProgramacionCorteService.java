package com.upc.jadesbackend.services;

import com.upc.jadesbackend.repositories.ClienteRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

@Service
public class ProgramacionCorteService {
    private static final Logger log = LoggerFactory.getLogger(ProgramacionCorteService.class);
    private final ClienteRepositorio clientes;
    private final GeneracionCorteService generacion;

    public ProgramacionCorteService(ClienteRepositorio clientes, GeneracionCorteService generacion) {
        this.clientes = clientes;
        this.generacion = generacion;
    }

    @Scheduled(fixedDelay = 60000)
    public void generarCortes() {
        LocalDateTime ahora = LocalDateTime.now(FacturacionCorteService.ZONA_PERU);
        for (Object[] cliente : clientes.identificarClientesParaCorte()) {
            try {
                generacion.generarPendientes((Long) cliente[0], (Long) cliente[1], ahora);
            } catch (RuntimeException e) {
                log.warn("No se pudo generar el corte del cliente {}: {}", cliente[0], e.getMessage());
            }
        }
    }
}

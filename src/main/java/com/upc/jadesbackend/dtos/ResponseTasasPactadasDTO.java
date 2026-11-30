package com.upc.jadesbackend.dtos;

import com.upc.jadesbackend.entities.CondicionesAplicadas;
import java.math.BigDecimal;

public record ResponseTasasPactadasDTO(
        String tipo, BigDecimal valor, String periodo, String capitalizacion,
        String tipoMora, BigDecimal valorMora, String periodoMora, String capitalizacionMora,
        BigDecimal tasaMoraDiaria
) {
    public static ResponseTasasPactadasDTO desde(CondicionesAplicadas condiciones, BigDecimal tasaMoraDiaria) {
        if (condiciones == null) return null;
        return new ResponseTasasPactadasDTO(condiciones.getTipo(), condiciones.getValor(),
                condiciones.getPeriodo(), condiciones.getCapitalizacion(), condiciones.getTipoMora(),
                condiciones.getValorMora(), condiciones.getPeriodoMora(), condiciones.getCapitalizacionMora(), tasaMoraDiaria);
    }
}

package com.upc.jadesbackend.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "reporte_corte", uniqueConstraints = @UniqueConstraint(
        name = "uk_reporte_corte_cliente_fecha", columnNames = {"id_cliente", "fecha_corte"}))
public class ReporteCorte {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_reporte_corte")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente idCliente;

    @Column(name = "fecha_corte", nullable = false)
    private LocalDateTime fechaCorte;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime fechaGeneracion;

    @Column(name = "listado", nullable = false, columnDefinition = "text")
    private String listado;
}

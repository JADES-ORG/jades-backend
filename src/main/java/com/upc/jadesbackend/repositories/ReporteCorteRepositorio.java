package com.upc.jadesbackend.repositories;

import com.upc.jadesbackend.entities.ReporteCorte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReporteCorteRepositorio extends JpaRepository<ReporteCorte, Long> {
    Optional<ReporteCorte> findByIdCliente_IdAndFechaCorte(Long idCliente, LocalDateTime fechaCorte);

    List<ReporteCorte> findAllByIdCliente_IdAndFechaCorteGreaterThanEqualAndFechaCorteLessThanOrderByFechaCorteAsc(
            Long idCliente, LocalDateTime inicio, LocalDateTime fin);

    @Query("select r.fechaCorte from ReporteCorte r where r.idCliente.id = :idCliente")
    List<LocalDateTime> fechasGeneradas(@Param("idCliente") Long idCliente);
}

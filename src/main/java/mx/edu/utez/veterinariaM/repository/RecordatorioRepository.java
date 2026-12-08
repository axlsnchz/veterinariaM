package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.EstadoRecordatorio;
import mx.edu.utez.veterinariaM.model.Recordatorio;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface RecordatorioRepository extends JpaRepository<Recordatorio, Long> {

    boolean existsByCitaId(Long citaId);

    boolean existsByVacunacionId(Long vacunacionId);

    Page<Recordatorio> findAllByOrderByFechaEnvioDescIdDesc(Pageable pageable);

    /**
     * 7.2 Seguimiento: envíos FALLIDOS o citas sin confirmar 4 horas después del envío,
     * que aún no tienen un resultado definitivo de llamada (null o NO_CONTESTO).
     */
    @Query("""
            select r from Recordatorio r
            where (r.resultadoLlamada is null or r.resultadoLlamada = mx.edu.utez.veterinariaM.model.ResultadoLlamada.NO_CONTESTO)
              and (
                r.estado = mx.edu.utez.veterinariaM.model.EstadoRecordatorio.FALLIDO
                or (r.cita is not null and r.estado = mx.edu.utez.veterinariaM.model.EstadoRecordatorio.ENVIADO and r.fechaEnvio <= :limite)
              )
            order by r.fechaEnvio asc
            """)
    List<Recordatorio> pendientesSeguimiento(@Param("limite") LocalDateTime limite);

    List<Recordatorio> findByEstadoOrderByFechaEnvioDesc(EstadoRecordatorio estado);
}

package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Cita;
import mx.edu.utez.veterinariaM.model.EstadoCita;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface CitaRepository extends JpaRepository<Cita, Long> {

    List<Cita> findByVeterinarioIdAndInicioBetweenOrderByInicio(Long vetId, LocalDateTime desde, LocalDateTime hasta);

    List<Cita> findByInicioBetweenOrderByInicio(LocalDateTime desde, LocalDateTime hasta);

    List<Cita> findByMascotaClienteIdOrderByInicioDesc(Long clienteId);

    long countByMascotaClienteIdAndEstadoInAndInicioAfter(Long clienteId, Collection<EstadoCita> estados, LocalDateTime despues);
}

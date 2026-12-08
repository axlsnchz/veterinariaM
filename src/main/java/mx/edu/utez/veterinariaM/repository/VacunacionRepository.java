package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Vacunacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface VacunacionRepository extends JpaRepository<Vacunacion, Long> {

    List<Vacunacion> findByMascotaIdOrderByFechaAplicacionDescIdDesc(Long mascotaId);

    List<Vacunacion> findByProximaDosisBetween(LocalDate desde, LocalDate hasta);
}

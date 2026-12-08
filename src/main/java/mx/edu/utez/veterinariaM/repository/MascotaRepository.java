package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Mascota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MascotaRepository extends JpaRepository<Mascota, Long> {

    List<Mascota> findByActivoTrueAndClienteActivoTrueOrderByNombre();
}

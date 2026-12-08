package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Servicio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {

    List<Servicio> findByActivoTrueOrderByNombre();

    List<Servicio> findAllByOrderByNombre();

    List<Servicio> findByNombreIgnoreCase(String nombre);

    List<Servicio> findByPrecioIsNull();
}
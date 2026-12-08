package mx.edu.utez.veterinariaM.repository;

import jakarta.persistence.LockModeType;
import mx.edu.utez.veterinariaM.model.CategoriaProducto;
import mx.edu.utez.veterinariaM.model.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    Optional<Producto> findByCodigoIgnoreCase(String codigo);

    List<Producto> findByActivoTrueOrderByNombre();

    List<Producto> findByActivoTrueAndCategoriaInOrderByNombre(Collection<CategoriaProducto> categorias);

    @Query("select count(p) from Producto p where p.activo = true and p.existencia <= p.stockMinimo")
    long contarBajoStock();

    @Query("""
            select p from Producto p
            where (lower(p.nombre) like lower(concat('%', :q, '%')) or lower(p.codigo) like lower(concat('%', :q, '%')))
              and (:categoria is null or p.categoria = :categoria)
              and (:soloBajo = false or p.existencia <= p.stockMinimo)
              and (:activo is null or p.activo = :activo)
            """)
    Page<Producto> buscar(@Param("q") String q, @Param("categoria") CategoriaProducto categoria,
                          @Param("soloBajo") boolean soloBajo, @Param("activo") Boolean activo, Pageable pageable);

    /** Bloquea la fila mientras se suma o descuenta existencia (evita que dos movimientos se pisen). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> bloquear(@Param("id") Long id);
}
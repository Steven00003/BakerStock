package com.bakerstock.repositorio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bakerstock.dominio.EstadoOrdenCompra;
import com.bakerstock.dominio.OrdenCompra;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

	/**
	 * Pares (id de insumo, id de orden) de las órdenes en curso, de la más
	 * reciente a la más antigua, para marcar cada insumo una sola vez.
	 */
	@Query("""
			select d.insumo.id, d.ordenCompra.id from DetalleOrdenCompra d
			where d.ordenCompra.estado in :estados
			order by d.ordenCompra.id desc
			""")
	List<Object[]> findInsumosConOrdenEnCurso(@Param("estados") Collection<EstadoOrdenCompra> estados);

	@EntityGraph(attributePaths = {"proveedor", "creadaPor", "detalles", "detalles.insumo"})
	List<OrdenCompra> findAllByOrderByFechaDescIdDesc();

	@EntityGraph(attributePaths = {"proveedor", "creadaPor", "detalles", "detalles.insumo"})
	List<OrdenCompra> findByEstadoOrderByFechaDescIdDesc(EstadoOrdenCompra estado);

	@EntityGraph(attributePaths = {"proveedor", "creadaPor", "detalles", "detalles.insumo"})
	Optional<OrdenCompra> findWithDetallesById(Long id);

	long countByEstado(EstadoOrdenCompra estado);
}
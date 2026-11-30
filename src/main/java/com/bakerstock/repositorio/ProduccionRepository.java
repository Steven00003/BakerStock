package com.bakerstock.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bakerstock.dominio.Produccion;
import com.bakerstock.dominio.Receta;

public interface ProduccionRepository extends JpaRepository<Produccion, Long> {

	@EntityGraph(attributePaths = {"receta", "receta.producto", "usuario"})
	List<Produccion> findAllByOrderByFechaDescIdDesc();

	@EntityGraph(attributePaths = {"receta", "receta.producto", "usuario"})
	Optional<Produccion> findWithRecetaById(Long id);

	Optional<Produccion> findFirstByRecetaOrderByFechaDescIdDesc(Receta receta);

	Optional<Produccion> findFirstByOrderByFechaDescIdDesc();

	long countByFechaBetween(java.time.LocalDate desde, java.time.LocalDate hasta);

	@org.springframework.data.jpa.repository.Query("select coalesce(sum(p.cantidadObtenida), 0) from Produccion p where p.fecha between :desde and :hasta")
	java.math.BigDecimal sumCantidadObtenidaByFechaBetween(@org.springframework.data.repository.query.Param("desde") java.time.LocalDate desde, @org.springframework.data.repository.query.Param("hasta") java.time.LocalDate hasta);
}
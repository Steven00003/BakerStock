package com.bakerstock.dominio;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "receta")
public class Receta {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotBlank(message = "{validacion.receta.nombre.obligatorio}")
	@Column(nullable = false, unique = true)
	private String nombre;

	@NotNull(message = "{validacion.receta.rendimiento.obligatorio}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.receta.rendimiento.positivo}")
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal rendimiento;

	@NotBlank(message = "{validacion.receta.nombre.obligatorio}")
	@Column(name = "unidad_rendimiento", nullable = false)
	private String unidadRendimiento;

	@Size(min = 1, message = "{validacion.receta.insumos.obligatorios}")
	@jakarta.validation.Valid
	@OneToMany(mappedBy = "receta", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<RecetaInsumo> insumos = new ArrayList<>();

	@OneToOne(mappedBy = "receta", cascade = CascadeType.ALL, orphanRemoval = true)
	private Producto producto;

	public Long getId() {
		return id;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public BigDecimal getRendimiento() {
		return rendimiento;
	}

	public void setRendimiento(BigDecimal rendimiento) {
		this.rendimiento = rendimiento;
	}

	public String getUnidadRendimiento() {
		return unidadRendimiento;
	}

	public void setUnidadRendimiento(String unidadRendimiento) {
		this.unidadRendimiento = unidadRendimiento;
	}

	public List<RecetaInsumo> getInsumos() {
		return insumos;
	}

	public void setInsumos(List<RecetaInsumo> insumos) {
		this.insumos = insumos;
	}

	public Producto getProducto() {
		return producto;
	}

	public void setProducto(Producto producto) {
		this.producto = producto;
	}
}
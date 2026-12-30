package com.empleosvm.empleovm.controllers;

import com.empleosvm.empleovm.dto.request.EmpleoRequestDTO;
import com.empleosvm.empleovm.dto.response.EmpleoResponseDTO;
import com.empleosvm.empleovm.model.entity.Empleo;
import com.empleosvm.empleovm.security.Permisos;
import com.empleosvm.empleovm.repository.EmpleoRepository;
import com.empleosvm.empleovm.service.CloudinaryService;
import com.empleosvm.empleovm.service.interfaces.IEmpleoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/empleos")
public class EmpleoController {

    private final EmpleoRepository empleoRepository;
    private final IEmpleoService empleoService;
    private final CloudinaryService cloudinaryService;
    private final Permisos permisos;

    public EmpleoController(EmpleoRepository empleoRepository, IEmpleoService empleoService,
            CloudinaryService cloudinaryService,
            Permisos permisos) {
        this.empleoRepository = empleoRepository;
        this.empleoService = empleoService;
        this.cloudinaryService = cloudinaryService;
        this.permisos = permisos;
    }

    // ─── 1. Listar todos (con auto-pausa por vencimiento) ────────────────────
    @GetMapping
    public ResponseEntity<List<EmpleoResponseDTO>> listar() {
        pausarVencidos();
        return ResponseEntity.ok(empleoService.listarTodos());
    }

    // ─── 2. Buscar por ID (registra vista) ───────────────────────────────────
    @GetMapping("/{id}")
    public ResponseEntity<?> obtenerPorId(@PathVariable Long id) {
        try {
            empleoRepository.findById(id).ifPresent(e -> {
                e.setVistas(e.getVistas() + 1);
                empleoRepository.save(e);
            });
            EmpleoResponseDTO empleo = empleoService.buscarPorId(id);
            if (empleo != null)
                return ResponseEntity.ok(empleo);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "El empleo con ID " + id + " no existe."));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 3. Búsqueda avanzada ─────────────────────────────────────────────────
    @GetMapping("/buscar")
    public ResponseEntity<List<EmpleoResponseDTO>> buscar(
            @RequestParam(required = false, defaultValue = "") String titulo,
            @RequestParam(required = false, defaultValue = "") String ubicacion,
            @RequestParam(required = false) Double sueldoMin,
            @RequestParam(required = false) Double sueldoMax,
            @RequestParam(required = false, defaultValue = "true") boolean soloActivos) {

        pausarVencidos();

        List<EmpleoResponseDTO> todos = titulo.isBlank()
                ? empleoService.listarTodos()
                : empleoService.buscarPorTitulo(titulo);

        List<EmpleoResponseDTO> filtrados = todos.stream()
                .filter(e -> !soloActivos || e.isActivo())
                .filter(e -> ubicacion.isBlank() ||
                        (e.getUbicacion() != null &&
                                e.getUbicacion().toLowerCase().contains(ubicacion.toLowerCase())))
                .filter(e -> sueldoMin == null || (e.getSueldo() != null && e.getSueldo() >= sueldoMin))
                .filter(e -> sueldoMax == null || (e.getSueldo() != null && e.getSueldo() <= sueldoMax))
                .collect(Collectors.toList());

        return ResponseEntity.ok(filtrados);
    }

    // ─── 4. Publicar con foto ─────────────────────────────────────────────────
    @PostMapping("/con-foto")
    public ResponseEntity<?> publicarConFoto(
            @RequestParam("titulo") String titulo,
            @RequestParam("descripcion") String descripcion,
            @RequestParam("ubicacion") String ubicacion,
            @RequestParam("empresa") String empresa,
            @RequestParam("idUsuario") Long idUsuario,
            @RequestParam(value = "sueldo", required = false) Double sueldo,
            @RequestParam(value = "tipoAviso", defaultValue = "CONTRATA") Empleo.TipoAviso tipoAviso,
            @RequestParam(value = "contacto", required = false) String contacto,
            @RequestParam(value = "fechaVencimiento", required = false) String fechaVencimientoStr,
            @RequestParam(value = "archivo", required = false) MultipartFile archivo) {
        permisos.exigirUsuario(idUsuario);

        if (titulo == null || titulo.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "El título es obligatorio."));
        if (descripcion == null || descripcion.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "La descripción es obligatoria."));
        if (sueldo != null && sueldo <= 0)
            return ResponseEntity.badRequest().body(Map.of("error", "El sueldo debe ser mayor a 0."));

        try {
            String imagenUrl = null;

            if (archivo != null && !archivo.isEmpty()) {
                String contentType = archivo.getContentType();
                if (contentType == null || !contentType.startsWith("image/")) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Solo se permiten imágenes (jpg, png, gif)."));
                }

                String validationError = validarMagicBytesImagen(archivo);
                if (validationError != null) {
                    return ResponseEntity.badRequest().body(Map.of("error", validationError));
                }
                imagenUrl = cloudinaryService.uploadImage(archivo, "empleovm/fotos");
            }

            EmpleoRequestDTO dto = new EmpleoRequestDTO();
            dto.setTitulo(titulo.trim());
            dto.setDescripcion(descripcion.trim());
            dto.setUbicacion(ubicacion.trim());
            dto.setEmpresa(empresa.trim());
            dto.setIdUsuario(idUsuario);
            dto.setSueldo(sueldo);
            dto.setTipoAviso(tipoAviso);
            dto.setContacto(contacto);
            dto.setImagenUrl(imagenUrl);

            if (fechaVencimientoStr != null && !fechaVencimientoStr.isBlank()) {
                try {
                    String fv = fechaVencimientoStr.contains("T")
                            ? fechaVencimientoStr
                            : fechaVencimientoStr + "T00:00:00";
                    dto.setFechaVencimiento(LocalDateTime.parse(fv));
                } catch (Exception ignored) {
                }
            }

            EmpleoResponseDTO resultado = empleoService.publicarEmpleo(dto);
            return new ResponseEntity<>(resultado, HttpStatus.CREATED);

        } catch (Exception e) {
            log.error("Error al publicar empleo", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al publicar: " + e.getMessage()));
        }
    }

    // ─── 5. Publicar sin foto (JSON) ──────────────────────────────────────────
    @PostMapping
    public ResponseEntity<EmpleoResponseDTO> publicar(@RequestBody EmpleoRequestDTO dto) {
        permisos.exigirUsuario(dto.getIdUsuario());
        return new ResponseEntity<>(empleoService.publicarEmpleo(dto), HttpStatus.CREATED);
    }

    // ─── 6. Editar vacante existente ──────────────────────────────────────────
    @PutMapping("/{id}")
    public ResponseEntity<?> editarEmpleo(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        exigirDueno(id);
        try {
            Empleo empleo = empleoRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("No existe el empleo con ID: " + id));

            if (body.containsKey("titulo")) {
                String t = body.get("titulo").toString().trim();
                if (t.isBlank())
                    return ResponseEntity.badRequest().body(Map.of("error", "El título no puede estar vacío."));
                empleo.setTitulo(t);
            }
            if (body.containsKey("descripcion")) {
                String d = body.get("descripcion").toString().trim();
                if (d.isBlank())
                    return ResponseEntity.badRequest().body(Map.of("error", "La descripción no puede estar vacía."));
                empleo.setDescripcion(d);
            }
            if (body.containsKey("ubicacion")) {
                empleo.setUbicacion(body.get("ubicacion").toString().trim());
            }
            if (body.containsKey("contacto")) {
                Object c = body.get("contacto");
                String contacto = c == null ? "" : c.toString().trim();
                if (contacto.isBlank() && empleo.getTipoAviso() == Empleo.TipoAviso.OFRECE)
                    return ResponseEntity.badRequest().body(Map.of("error", "Dejá un teléfono o email de contacto."));
                empleo.setContacto(contacto.isBlank() ? null : contacto);
            }
            if (body.containsKey("sueldo") && body.get("sueldo") == null) {
                empleo.setSueldo(null);
            } else if (body.containsKey("sueldo")) {
                try {
                    double s = Double.parseDouble(body.get("sueldo").toString());
                    if (s <= 0)
                        return ResponseEntity.badRequest().body(Map.of("error", "El sueldo debe ser mayor a 0."));
                    empleo.setSueldo(s);
                } catch (NumberFormatException ex) {
                    return ResponseEntity.badRequest().body(Map.of("error", "El sueldo debe ser un número válido."));
                }
            }
            if (body.containsKey("fechaVencimiento")) {
                Object fv = body.get("fechaVencimiento");
                if (fv == null || fv.toString().isBlank()) {
                    empleo.setFechaVencimiento(null);
                } else {
                    try {
                        String fvStr = fv.toString().contains("T") ? fv.toString() : fv.toString() + "T00:00:00";
                        LocalDateTime ldt = LocalDateTime.parse(fvStr);
                        empleo.setFechaVencimiento(ldt);
                        // Si la nueva fecha es futura, reactivar
                        if (ldt.isAfter(LocalDateTime.now()))
                            empleo.setActivo(true);
                    } catch (Exception ex) {
                        return ResponseEntity.badRequest()
                                .body(Map.of("error", "Formato de fecha inválido. Usar YYYY-MM-DD."));
                    }
                }
            }

            empleoRepository.save(empleo);
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Vacante actualizada correctamente.",
                    "id", empleo.getId(),
                    "titulo", empleo.getTitulo()));
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Error inesperado al editar empleo {}", id, ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error inesperado: " + ex.getMessage()));
        }
    }

    // ─── 7. Registrar vista manualmente ──────────────────────────────────────
    @PostMapping("/{id}/vista")
    public ResponseEntity<Map<String, Object>> registrarVista(@PathVariable Long id) {

        return empleoRepository.findById(id)
                .map(e -> {
                    e.setVistas(e.getVistas() + 1);
                    empleoRepository.save(e);

                    return ResponseEntity.ok(
                            Map.of("vistas", (Object) e.getVistas()));
                })
                .orElse(
                        ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(Map.of("error", (Object) "Empleo no encontrado.")));
    }

    // ─── 8. Eliminar ──────────────────────────────────────────────────────────
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        exigirDueno(id);
        try {
            empleoService.eliminar(id);
            return ResponseEntity.ok(Map.of("mensaje", "Empleo eliminado correctamente."));
        } catch (Exception e) {
            log.error("Error al eliminar empleo {}", id, e);
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 9. Eliminar múltiples por IDs (batch) ─────────────────────────────────
    @DeleteMapping("/batch")
    public ResponseEntity<?> eliminarBatch(@RequestBody List<Long> ids) {
        ids.forEach(this::exigirDueno);
        try {
            List<Long> eliminados = new java.util.ArrayList<>();
            List<Long> noEncontrados = new java.util.ArrayList<>();
            for (Long id : ids) {
                if (empleoRepository.existsById(id)) {
                    empleoRepository.deleteByIdManual(id);
                    eliminados.add(id);
                } else {
                    noEncontrados.add(id);
                }
            }
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Eliminados: " + eliminados.size(),
                    "eliminados", eliminados,
                    "noEncontrados", noEncontrados));
        } catch (Exception e) {
            log.error("Error al eliminar empleos en batch", e);
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ─── 10. Cambiar estado activo/pausado ─────────────────────────────────────
    @PatchMapping("/{id}/cambiar-estado")
    public ResponseEntity<?> cambiarEstado(@PathVariable Long id) {
        exigirDueno(id);
        try {
            Empleo e = empleoRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("No existe el empleo con ID: " + id));
            e.setActivo(!e.isActivo());
            empleoRepository.save(e);
            return ResponseEntity.ok(Map.of(
                    "nuevoEstado", e.isActivo(),
                    "mensaje", e.isActivo() ? "Empleo activado" : "Empleo pausado"));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
        }
    }

    // ─── Helper: pausar automáticamente los avisos vencidos ──────────────────
    private void pausarVencidos() {
        try {
            LocalDateTime ahora = LocalDateTime.now();
            List<Empleo> vencidos = empleoRepository.findByActivoTrue().stream()
                    .filter(e -> e.getFechaVencimiento() != null && e.getFechaVencimiento().isBefore(ahora))
                    .collect(Collectors.toList());
            if (!vencidos.isEmpty()) {
                vencidos.forEach(e -> e.setActivo(false));
                empleoRepository.saveAll(vencidos);
            }
        } catch (Exception ignored) {
        }
    }

    private void exigirDueno(Long idEmpleo) {
        empleoRepository.findById(idEmpleo).ifPresent(e -> permisos.exigirDueno(e.getUsuario()));
    }

    private String validarMagicBytesImagen(MultipartFile archivo) {
        try (InputStream is = archivo.getInputStream()) {
            byte[] magic = new byte[4];
            int bytesRead = is.read(magic, 0, 4);
            if (bytesRead < 4)
                return "Archivo vacío o corrupto.";

            // JPEG: FF D8 FF
            if (magic[0] == (byte) 0xFF && magic[1] == (byte) 0xD8 && magic[2] == (byte) 0xFF)
                return null;
            // PNG: 89 50 4E 47
            if (magic[0] == (byte) 0x89 && magic[1] == 0x50 && magic[2] == 0x4E && magic[3] == 0x47)
                return null;
            // WEBP: 52 49 46 46 ... 57 45 42 50
            if (magic[0] == 0x52 && magic[1] == 0x49 && magic[2] == 0x46 && magic[3] == 0x46)
                return null;

            return "Formato de imagen no permitido. Solo JPG, PNG o WEBP.";
        } catch (Exception e) {
            log.error("Error al validar magic bytes de imagen", e);
            return "Error al validar la imagen.";
        }
    }
}
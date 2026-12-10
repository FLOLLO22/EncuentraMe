package utez.edu.mx.encuentrame.modules.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.encuentrame.kernel.ApiException;
import utez.edu.mx.encuentrame.kernel.ApiResponse;
import utez.edu.mx.encuentrame.modules.moderation.ModerationLog;

import java.util.List;

/** Categorías y zonas (ubicaciones generales). Lectura para todos; escritura solo ADMIN. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private final CategoryRepository categories;
    private final ZoneRepository zones;
    private final ModerationLog log;

    public record Item(Long id, String name, boolean active) {
    }

    public record ItemRequest(@NotBlank(message = "El nombre es obligatorio") @Size(max = 80, message = "Máximo 80 caracteres") String name,
                              @NotNull(message = "Indica si está activo") Boolean active) {
    }

    @GetMapping("/categories")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Item>>> listCategories(@RequestParam(defaultValue = "true") boolean onlyActive) {
        List<Category> list = onlyActive ? categories.findByActiveTrue(Sort.by("name")) : categories.findAll(Sort.by("name"));
        return ApiResponse.ok(list.stream().map(c -> new Item(c.getId(), c.getName(), c.isActive())).toList());
    }

    @GetMapping("/zones")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Item>>> listZones(@RequestParam(defaultValue = "true") boolean onlyActive) {
        List<Zone> list = onlyActive ? zones.findByActiveTrue(Sort.by("name")) : zones.findAll(Sort.by("name"));
        return ApiResponse.ok(list.stream().map(z -> new Item(z.getId(), z.getName(), z.isActive())).toList());
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<Item>> createCategory(@Valid @RequestBody ItemRequest req) {
        if (categories.existsByNameIgnoreCase(req.name().trim())) throw ApiException.conflict("Ya existe esa categoría");
        Category c = new Category();
        c.setName(req.name().trim());
        c.setActive(req.active());
        categories.save(c);
        log.record("CATEGORY_CREATED", "CATEGORY", c.getId(), c.getName());
        return ApiResponse.created(new Item(c.getId(), c.getName(), c.isActive()));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<Item>> updateCategory(@PathVariable Long id, @Valid @RequestBody ItemRequest req) {
        Category c = categories.findById(id).orElseThrow(() -> ApiException.notFound("Categoría no encontrada"));
        if (categories.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) throw ApiException.conflict("Ya existe esa categoría");
        c.setName(req.name().trim());
        c.setActive(req.active());
        log.record("CATEGORY_UPDATED", "CATEGORY", c.getId(), c.getName());
        return ApiResponse.ok(new Item(c.getId(), c.getName(), c.isActive()));
    }

    @PostMapping("/zones")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<Item>> createZone(@Valid @RequestBody ItemRequest req) {
        if (zones.existsByNameIgnoreCase(req.name().trim())) throw ApiException.conflict("Ya existe esa zona");
        Zone z = new Zone();
        z.setName(req.name().trim());
        z.setActive(req.active());
        zones.save(z);
        log.record("ZONE_CREATED", "ZONE", z.getId(), z.getName());
        return ApiResponse.created(new Item(z.getId(), z.getName(), z.isActive()));
    }

    @PutMapping("/zones/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<Item>> updateZone(@PathVariable Long id, @Valid @RequestBody ItemRequest req) {
        Zone z = zones.findById(id).orElseThrow(() -> ApiException.notFound("Zona no encontrada"));
        if (zones.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) throw ApiException.conflict("Ya existe esa zona");
        z.setName(req.name().trim());
        z.setActive(req.active());
        log.record("ZONE_UPDATED", "ZONE", z.getId(), z.getName());
        return ApiResponse.ok(new Item(z.getId(), z.getName(), z.isActive()));
    }
}

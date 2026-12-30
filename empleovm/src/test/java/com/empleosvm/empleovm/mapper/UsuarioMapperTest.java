package com.empleosvm.empleovm.mapper;

import com.empleosvm.empleovm.dto.request.UsuarioRequestDTO;
import com.empleosvm.empleovm.model.entity.Usuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsuarioMapperTest {

    private Usuario.Rol rolAlRegistrarseComo(String tipo) {
        UsuarioRequestDTO dto = new UsuarioRequestDTO();
        dto.setNombre("Ana");
        dto.setEmail("ana@example.com");
        dto.setTipo(tipo);
        return new UsuarioMapper().toEntity(dto).getTipo();
    }

    @Test
    void elRegistroNuncaCreaAdministradores() {
        assertEquals(Usuario.Rol.ROLE_USER, rolAlRegistrarseComo("ROLE_ADMIN"));
        assertEquals(Usuario.Rol.ROLE_USER, rolAlRegistrarseComo("role_admin"));
        assertEquals(Usuario.Rol.ROLE_EMPRESA, rolAlRegistrarseComo("ROLE_EMPRESA"));
    }
}

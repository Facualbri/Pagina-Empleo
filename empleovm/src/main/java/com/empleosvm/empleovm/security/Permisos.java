package com.empleosvm.empleovm.security;

import com.empleosvm.empleovm.model.entity.Usuario;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Verifica que quien hace el pedido sea el dueño del recurso o un administrador. */
@Component
public class Permisos {

    public void exigirUsuario(Long idUsuario) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            boolean esAdmin = auth.getAuthorities().stream()
                    .anyMatch(a -> Usuario.Rol.ROLE_ADMIN.name().equals(a.getAuthority()));
            if (esAdmin || (idUsuario != null && idUsuario.equals(auth.getDetails())))
                return;
        }
        throw new AccessDeniedException("No tenés permiso para hacer esto.");
    }

    public void exigirDueno(Usuario dueno) {
        exigirUsuario(dueno != null ? dueno.getId() : null);
    }
}

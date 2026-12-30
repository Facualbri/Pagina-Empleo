package com.empleosvm.empleovm.config;

import com.empleosvm.empleovm.model.entity.Empleo;
import com.empleosvm.empleovm.model.entity.Postulacion;
import com.empleosvm.empleovm.model.entity.Usuario;
import com.empleosvm.empleovm.repository.EmpleoRepository;
import com.empleosvm.empleovm.repository.PostulacionRepository;
import com.empleosvm.empleovm.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Carga personas y avisos ficticios. Solo existe en el perfil "demo", que usa una base en memoria. */
@Component
@Profile("demo")
@RequiredArgsConstructor
public class DatosDemo implements CommandLineRunner {

    public static final String CLAVE = "demo1234";
    private static final String CONTACTO = "Contacto de ejemplo";

    private final UsuarioRepository usuarios;
    private final EmpleoRepository empleos;
    private final PostulacionRepository postulaciones;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        usuario("Administración (ejemplo)", "admin@demo.local", Usuario.Rol.ROLE_ADMIN);
        Usuario panaderia = usuario("Panadería La Espiga (ejemplo)", "comercio@demo.local", Usuario.Rol.ROLE_EMPRESA);
        Usuario taller = usuario("Taller Don Raúl (ejemplo)", "taller@demo.local", Usuario.Rol.ROLE_EMPRESA);
        Usuario marta = usuario("Marta G. (ejemplo)", "vecina@demo.local", Usuario.Rol.ROLE_USER);
        Usuario lucas = usuario("Lucas P. (ejemplo)", "vecino@demo.local", Usuario.Rol.ROLE_USER);

        Usuario jorge = usuario("Jorge M. (ejemplo)", "gasista@demo.local", Usuario.Rol.ROLE_USER);

        Empleo mostrador = aviso(panaderia, Empleo.TipoAviso.CONTRATA, "Atención al público en panadería",
                "Turno mañana, de lunes a sábado. Buscamos una persona responsable y con buen trato.", 650000.0);
        aviso(taller, Empleo.TipoAviso.CONTRATA, "Ayudante de taller mecánico",
                "Jornada completa. No hace falta experiencia: enseñamos el oficio.", null);
        aviso(marta, Empleo.TipoAviso.CONTRATA, "Necesito pintor para una casa",
                "Dos habitaciones y un pasillo. Los materiales los pongo yo.", null);
        aviso(lucas, Empleo.TipoAviso.OFRECE, "Parquero: corte de pasto y jardines",
                "Tengo máquina propia. Disponible de tarde y los fines de semana.", null);
        aviso(jorge, Empleo.TipoAviso.OFRECE, "Gasista: instalaciones y arreglos",
                "Conexión de cocinas, calefones y estufas. Reviso pérdidas.", null);
        aviso(marta, Empleo.TipoAviso.OFRECE, "Cuidado de personas mayores",
                "Experiencia en cuidado de adultos mayores, con referencias.", null);

        Postulacion postulacion = new Postulacion();
        postulacion.setEmpleo(mostrador);
        postulacion.setPostulante(lucas);
        postulacion.setArchivoCv("");
        postulaciones.save(postulacion);
    }

    private Usuario usuario(String nombre, String email, Usuario.Rol rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(CLAVE));
        u.setTipo(rol);
        u.setLocalidad("Noetinger");
        return usuarios.save(u);
    }

    private Empleo aviso(Usuario autor, Empleo.TipoAviso tipo, String titulo, String descripcion, Double sueldo) {
        Empleo e = new Empleo();
        e.setUsuario(autor);
        e.setEmpresa(autor.getNombre());
        e.setTipoAviso(tipo);
        e.setTitulo(titulo);
        e.setDescripcion(descripcion + "\n\nAviso de ejemplo, no es una oferta real.");
        e.setSueldo(sueldo);
        e.setUbicacion("Noetinger");
        e.setContacto(CONTACTO);
        return empleos.save(e);
    }
}

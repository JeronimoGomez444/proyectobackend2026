package co.edu.autonoma.tracking_envios_api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configura la autenticación básica con contraseñas cifradas mediante BCrypt
 * y las reglas de autorización por rol para los endpoints de la API.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService usuarios(PasswordEncoder encoder) {
        UserDetails ana = User.withUsername("ana")
                .password(encoder.encode("ana123"))
                .roles("USUARIO")
                .build();
        UserDetails operador = User.withUsername("operador")
                .password(encoder.encode("operador123"))
                .roles("OPERADOR")
                .build();
        UserDetails repartidor = User.withUsername("repartidor")
                .password(encoder.encode("repartidor123"))
                .roles("REPARTIDOR")
                .build();
        UserDetails admin = User.withUsername("admin")
                .password(encoder.encode("admin123"))
                .roles("ADMIN")
                .build();
        return new InMemoryUserDetailsManager(ana, operador, repartidor, admin);
    }

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/estado").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/envios/*/auditoria-novedades").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/envios/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/envios").hasAnyRole("OPERADOR", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/envios/*/paquete").hasAnyRole("OPERADOR", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/envios/*/estado")
                                .hasAnyRole("OPERADOR", "REPARTIDOR", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/envios/*/novedades").hasAnyRole("REPARTIDOR", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/novedades/*/estado")
                                .hasAnyRole("REPARTIDOR", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/novedades/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }
}

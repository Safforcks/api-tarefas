package br.com.software.api_tarefas.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable()) //Desabilitar CSRF
                .cors(Customizer.withDefaults()) //Habilitar suporte ao CORS
                .sessionManagement(session -> session  //Desabilitar sessões no servidor
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth //Configurar permissões de acesso
                        .requestMatchers(  //Liberar o Swagger
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()
                        .anyRequest().authenticated() //Proteger os demais endpoints
                )
                .oauth2ResourceServer(oauth2 -> oauth2 //Habilitar autenticação JWT
                        .jwt(Customizer.withDefaults())).build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        //Converter a chave GUID em bytes
        var chave = jwtSecret.getBytes(StandardCharsets.UTF_8);

        //Configurar a chave de assinatura
        var secretKey = new SecretKeySpec(chave, "HmacSHA256");

        //Configurar a validação do token JWT
        return NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
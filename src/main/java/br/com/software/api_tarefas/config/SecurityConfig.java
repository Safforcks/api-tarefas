package br.com.software.api_tarefas.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable()) //Desabilitar CSRF
                .cors(Customizer.withDefaults()) //Habilitar CORS
                .sessionManagement(session -> session //Desabilitar sessões no servidor
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth //Configurar permissões de acesso
                        .requestMatchers( //Liberar o Swagger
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
        return token -> {
            try {

                //Validar a assinatura e a expiração do token
                //Utilizando a mesma biblioteca da API de autenticação
                var resultado = Jwts.parser().setSigningKey(jwtSecret).parseClaimsJws(token);

                //Verificar o algoritmo de assinatura
                if (!"HS256".equals(resultado.getHeader().getAlgorithm())) {
                    throw new BadJwtException("Algoritmo JWT inválido.");
                }

                var claims = resultado.getBody(); //Obter os dados do token

                //Verificar os campos obrigatórios
                if (claims.getIssuedAt() == null || claims.getExpiration() == null || claims.getSubject() == null) {
                    throw new BadJwtException("Token JWT incompleto.");
                }

                //Converter o token para o padrão do Spring Security
                return Jwt.withTokenValue(token).headers(headers ->
                                headers.putAll(resultado.getHeader()))
                        .claims(dados -> dados.putAll(claims))
                        .issuedAt(claims.getIssuedAt().toInstant())
                        .expiresAt(claims.getExpiration().toInstant())
                        .build();

            } catch (JwtException | IllegalArgumentException e) {
                throw new BadJwtException("Token JWT inválido ou expirado.", e);
            }
        };
    }
}
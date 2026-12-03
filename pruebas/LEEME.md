# Pruebas de la app (ejecutadas el 2026-12-03, con el backend encendido)

Resultado: **288 pruebas, 288 pasan, 0 saltadas, 0 fallas.** Cobertura de líneas: **86,27 %** (4085 de 4735).

Se abren en el navegador, sin compilar:

- [`cobertura/html/index.html`](cobertura/html/index.html): informe de cobertura (JaCoCo).
- [`resultados-html/index.html`](resultados-html/index.html): cada prueba y su resultado.
- `resultados-xml/`: los mismos resultados en XML (JUnit). `cobertura/coberturaLogica.xml`: la cobertura en XML.
- `salida-consola.txt`: lo que escribió `gradlew testDebugUnitTest --rerun coberturaLogica`.

Para generarlos de nuevo: `gradlew coberturaLogica` (con el backend encendido para que `IntegracionBackendTest` no se salte).

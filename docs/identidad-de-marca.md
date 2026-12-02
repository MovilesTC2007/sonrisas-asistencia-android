# Identidad de marca — Sonrisas de Cristal (app de asistencia)

Este documento describe el sistema visual de la app, derivado de los colores reales del logo institucional en lugar de valores genéricos de Material 3. Es la fuente de verdad para diseño e implementación; `app/src/main/java/mx/tec/sonrisas/asistencia/ui/theme/` es su traducción directa a Jetpack Compose.

Estado: el logo como imagen no aparece en ninguna pantalla. La identidad vive en la mascota, la tipografía y el morado de marca.

## 1. Principio rector

La app la usan cuidadoras y personal de una fundación de estancias infantiles, de pie, entre turnos, muchas veces con prisa. El sistema prioriza:

- **Contacto grande y legible** antes que densidad de información.
- **Calidez sin infantilizar** — es una herramienta de trabajo, no una app para niños, aunque la institución cuide niños.
- **Un acento de color con intención**, no seis colores compitiendo por atención.

## 2. Paleta

Todos los colores con acento parten de las cinco estrellas del logo original (rojo, naranja, amarillo, verde, azul). El morado es el color de marca dominante; el arcoíris queda reducido a chispas de acento y a los chips de estado, donde el color comunica significado real (a tiempo / retardo / falta).

| Token | Hex | Kotlin (`ui/theme/Color.kt`) | Uso |
|---|---|---|---|
| Morado | `#6C4FD1` | `BrandPurple` | Color de marca. Botones primarios, texto de enlaces, mascota. |
| Morado profundo | `#241B3D` | `BrandPurpleDeep` | Tarjeta "isla" oscura (identidad institucional en pantallas con sesión). |
| Morado claro | `#EDE7FB` | `BrandPurpleLight` | Fondos tintados (botón secundario, chip de icono). |
| Morado texto | `#5A3FC4` | `BrandPurpleDeepText` | Texto/iconos sobre fondos tintados en morado claro. |
| Crema | `#FBF6ED` | `BgCream` | Fondo base de pantalla. Nunca blanco puro — da calidez. |
| Blanco | `#FFFFFF` | `SurfaceWhite` | Tarjetas de contenido (formularios, listas). |
| Tinta primaria | `#241F33` | `InkPrimary` | Texto principal. |
| Tinta suave | `#6E6680` | `InkSoft` | Texto secundario. |
| Tinta débil | `#8B839C` | `InkFaint` | Etiquetas, metadatos. |
| Línea | `#ECE6DA` | `LineColor` | Bordes y divisores sutiles. |
| Verde | `#2FBE86` | `AccentGreen` | Estado "a tiempo" / "aprobada". |
| Amarillo | `#FFC83D` | `AccentYellow` | Estado "retardo menor" / "pendiente". |
| Naranja | `#FF9F43` | `AccentOrange` | Estado "retardo mayor". |
| Rojo | `#FF6B6B` | `AccentRed` | Estado "falta" / "rechazada". |
| Azul | `#3DA9FC` | `AccentBlue` | Estado "información". |

**Regla de uso:** el morado es el único color con peso visual fuerte (botones, títulos de enlace). Los colores del arcoíris solo aparecen en: (a) chips de estado, donde el color es información, no decoración; y (b) chispas pequeñas junto a la mascota. Si una pantalla nueva necesita "más color", la respuesta casi siempre es más espacio en blanco, no más acento.

## 3. Tipografía

Dos familias, cada una con un trabajo distinto — ninguna es Lato ni Inter.

- **Poppins** (SemiBold / Bold) — títulos, nombres de pantalla, botones, la mascota habla en Poppins. Geométrica, redondeada, segura a tamaños grandes.
- **Plus Jakarta Sans** (Regular / Medium / SemiBold) — cuerpo, etiquetas de campo, valores de formulario, texto de chips.

| Estilo | Fuente | Tamaño | Uso |
|---|---|---|---|
| Display | Poppins Bold | 23 | Titular de bienvenida ("Cada turno, con una sonrisa.") |
| Title | Poppins SemiBold | 17 | Nombre de pantalla / saludo en tarjeta oscura |
| Button | Poppins SemiBold | 15.5 | Texto de todos los botones |
| Body | Plus Jakarta Sans Medium | 14.5 | Valores de campo, contenido principal |
| Label | Plus Jakarta Sans SemiBold | 11.5, +2% tracking | Etiquetas de campo, eyebrows en mayúsculas |
| Caption | Plus Jakarta Sans Medium | 12 | Texto de chips, metadatos |

## 4. Espaciado y radios

Escala de espaciado (`ui/theme/Spacing.kt`): `4 · 8 · 12 · 16 · 20 · 24` dp.

Radios (`ui/theme/Shape.kt`) — cuanto más redondeado, más "accionable":

| Token | Valor | Uso |
|---|---|---|
| `RadiusSm` | 10dp | Chips de icono pequeños |
| `RadiusMd` | 16dp | Islas pequeñas, campos de formulario |
| `RadiusLg` | 22dp | Tarjetas grandes (hero, formulario) |
| `RadiusPill` | 999dp | Todos los botones |

## 5. Elevación

Sombras suaves y difusas — nunca el offset duro tipo "botón 3D" de la primera iteración explorada. Transmiten calma, no juego.

## 6. Mascota

Personaje original dibujado para este proyecto — no proviene de ninguna referencia externa. Cuerpo morado en forma de blob orgánico, cara simple (ojos, mejillas sonrosadas, sonrisa), un brazo saludando, acompañado de chispas de color del arcoíris del logo. Su rol:

- Aparece en la pantalla de bienvenida y en momentos de onboarding.
- Candidata natural para estados vacíos ("Aún no hay registros") y confirmaciones positivas más adelante.
- **No** aparece en pantallas de trabajo denso (listas, paneles de dirección, estadísticas) — ahí el tono es más sobrio.

Aún no está implementada como componente Compose — vive como ilustración en el editor en vivo (ver §8) hasta que se construya la pantalla de Bienvenida.

## 7. Voz y tono

- Español de México, trato de "tú".
- Copys cortos, directos, sin tecnicismos ("Registra tu turno en segundos", no "Optimiza tu flujo de check-in").
- La calidez va en el tono, no en exceso de signos de exclamación.

## 8. Dónde vive esto

- **Figma** (archivo original compartido): variables y componentes base construidos ahí; pantallas "Bienvenida" e "Inicio de sesión" reconstruidas con este sistema. El resto de las 17 pantallas originales quedó pendiente de migrar por un límite de la API de Figma — seguir desde ahí al retomar.
- **Editor en vivo** (artefacto compartido con el equipo): las 18 pantallas completas, con los mismos tokens de color/tipografía/forma editables en vivo. Es la referencia visual más completa y actualizada del sistema — útil para comparar contra la implementación en código.
- **Kotlin** (`app/src/main/java/mx/tec/sonrisas/asistencia/ui/theme/`): `Color.kt`, `Type.kt`, `Shape.kt`, `Spacing.kt`, `Theme.kt` — el sistema de tokens integrado al proyecto real. Las pantallas en sí (Login, Bienvenida, etc.) todavía no están construidas como Composables; este commit cubre el sistema de diseño, no las pantallas.

## 9. Próximos pasos

1. Agregar los archivos reales de Poppins y Plus Jakarta Sans (ver §3).
2. Construir las pantallas como Composables reutilizando `SonrisasAsistenciasTheme`, en el mismo orden explorado en el editor en vivo: Bienvenida → Inicio de sesión → Crear cuenta con invitación → Permiso de ubicación → Registro diario (entrada/salida, confirmaciones, fuera de rango, sin conexión) → Mi actividad (asistencias, solicitudes) → Responsable de estancia → Dirección.
3. Diseñar el esquema oscuro cuando haga falta — `Theme.kt` ya deja el punto de extensión listo.

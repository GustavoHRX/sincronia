package com.sincronia.app.ui.theme

import androidx.compose.ui.graphics.Color

// Tema claro: tokens da seção 9 da especificação (contrastes conferidos pelo WCAG).
val Blue = Color(0xFF1565C0)
val BlueOn = Color(0xFFFFFFFF)
val BlueContainer = Color(0xFFD6E6FF)
val BlueOnContainer = Color(0xFF0A2A5E)
val LightBlue = Color(0xFF0277BD)
val LightBlueOn = Color(0xFFFFFFFF)
val LightBlueContainer = Color(0xFFE3F2FD)
val LightBlueOnContainer = Color(0xFF0D1B2A)
val Accent = Color(0xFF42A5F5)
val AccentOn = Color(0xFF0A2A5E)
val White = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF4F8FD)
val OnSurfaceLight = Color(0xFF0D1B2A)
val OnSurfaceVariantLight = Color(0xFF505F73)
val OutlineLight = Color(0xFF6B7785)
val OutlineVariantLight = Color(0xFFC9D6E6)
val ErrorLight = Color(0xFFD32F2F)

// Tons do tema claro que a seção 9 não fixa: esquema TonalSpot da semente #1565C0
// (material-color-utilities, o mesmo algoritmo do Material Theme Builder).
// O tertiary container usa a paleta tonal de #42A5F5 para não puxar para o rosa.
val AccentContainerLight = Color(0xFFCFE5FF)
val AccentOnContainerLight = Color(0xFF001D34)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF93000A)
val InverseSurfaceLight = Color(0xFF2E3036)
val InverseOnSurfaceLight = Color(0xFFF0F0F7)
val InversePrimaryLight = Color(0xFFA9C7FF)
val SurfaceDimLight = Color(0xFFD9D9E0)
val SurfaceBrightLight = Color(0xFFF9F9FF)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF3F3FA)
val SurfaceContainerLight = Color(0xFFEDEDF4)
val SurfaceContainerHighLight = Color(0xFFE7E8EE)
val SurfaceContainerHighestLight = Color(0xFFE2E2E9)

// Tema escuro: esquema TonalSpot escuro da semente #1565C0.
// O tertiary vem da paleta tonal de #42A5F5 (o gerado seria rosado; a paleta é só azul).
val PrimaryDark = Color(0xFFA9C7FF)
val OnPrimaryDark = Color(0xFF08305F)
val PrimaryContainerDark = Color(0xFF274777)
val OnPrimaryContainerDark = Color(0xFFD6E3FF)
val InversePrimaryDark = Color(0xFF405F90)
val SecondaryDark = Color(0xFFBDC7DC)
val OnSecondaryDark = Color(0xFF283141)
val SecondaryContainerDark = Color(0xFF3E4758)
val OnSecondaryContainerDark = Color(0xFFDAE2F9)
val TertiaryDark = Color(0xFF99CBFF)
val OnTertiaryDark = Color(0xFF003355)
val TertiaryContainerDark = Color(0xFF004A78)
val OnTertiaryContainerDark = Color(0xFFCFE5FF)
val BackgroundDark = Color(0xFF111318)
val OnBackgroundDark = Color(0xFFE2E2E9)
val SurfaceVariantDark = Color(0xFF44474E)
val OnSurfaceVariantDark = Color(0xFFC4C6CF)
val InverseSurfaceDark = Color(0xFFE2E2E9)
val InverseOnSurfaceDark = Color(0xFF2E3036)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)
val OutlineDark = Color(0xFF8E9099)
val OutlineVariantDark = Color(0xFF44474E)
val SurfaceDimDark = Color(0xFF111318)
val SurfaceBrightDark = Color(0xFF37393E)
val SurfaceContainerLowestDark = Color(0xFF0C0E13)
val SurfaceContainerLowDark = Color(0xFF191C20)
val SurfaceContainerDark = Color(0xFF1D2024)
val SurfaceContainerHighDark = Color(0xFF282A2F)
val SurfaceContainerHighestDark = Color(0xFF33353A)

// Sprint 3: cor de destaque de cada modo (degradê da barra superior, nome do modo e avatar).
// Agenda usa o azul do tema; Hábitos, um verde com o mesmo contraste sobre o fundo (WCAG AA).
val AgendaModeLight = Blue
val AgendaModeDark = PrimaryDark
val HabitsModeLight = Color(0xFF2E7D32)
val HabitsModeDark = Color(0xFF8AD58E)

// Sprint 7: Metas is yellow, with a gradient from amber to light gold (request of 12/12). Yellow text fails
// AA on a light background, so the light theme writes in a dark gold (6.2:1 on white); the dark theme uses
// the light gold (13:1 on the dark background).
val GoalsModeLight = Color(0xFF7A5C00)
val GoalsModeDark = Color(0xFFFFD54F)
val GoldDeep = Color(0xFFFFB300)
val GoldLight = Color(0xFFFFE082)

// Sprint 7: the ring of a perfect day (every habit done). The only gold outside Metas: it is the prize of the day.
val GoldRingEdge = Color(0xFFB8860B)

package com.hksalameh.shoppinglist
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
private val Light=lightColorScheme(primary=Color(0xFF004541),onPrimary=Color.White,primaryContainer=Color(0xFF115E59),onPrimaryContainer=Color.White,secondary=Color(0xFF904D00),onSecondary=Color.White,secondaryContainer=Color(0xFFFFDCC0),onSecondaryContainer=Color(0xFF582D00),tertiary=Color(0xFF006D30),onTertiary=Color.White,background=Color(0xFFF6FAF6),onBackground=Color(0xFF181D1A),surface=Color.White,onSurface=Color(0xFF181D1A),surfaceVariant=Color(0xFFEBEFEB),onSurfaceVariant=Color(0xFF414946),outline=Color(0xFF74817E),outlineVariant=Color(0xFFBEC9C7),error=Color(0xFFAC3400))
private val Dark=darkColorScheme(primary=Color(0xFF8FD3CC),onPrimary=Color(0xFF003733),primaryContainer=Color(0xFF115E59),onPrimaryContainer=Color(0xFFD0F1EC),secondary=Color(0xFFFFB77D),onSecondary=Color(0xFF542900),secondaryContainer=Color(0xFF633600),onSecondaryContainer=Color(0xFFFFDBBC),background=Color(0xFF101412),onBackground=Color(0xFFDFE4E0),surface=Color(0xFF1C211E),onSurface=Color(0xFFDFE4E0),surfaceVariant=Color(0xFF2C3430),onSurfaceVariant=Color(0xFFBEC9C7),outline=Color(0xFF88948F),outlineVariant=Color(0xFF3F4947))
private val Arabic=FontFamily(Font(R.font.plex_regular),Font(R.font.plex_semibold,FontWeight.SemiBold),Font(R.font.plex_bold,FontWeight.Bold))
private val default=Typography()
private val type=Typography(headlineLarge=default.headlineLarge.copy(fontFamily=Arabic),headlineMedium=default.headlineMedium.copy(fontFamily=Arabic),headlineSmall=default.headlineSmall.copy(fontFamily=Arabic,fontSize=24.sp),titleLarge=default.titleLarge.copy(fontFamily=Arabic,fontSize=20.sp),titleMedium=default.titleMedium.copy(fontFamily=Arabic),titleSmall=default.titleSmall.copy(fontFamily=Arabic),bodyLarge=default.bodyLarge.copy(fontFamily=Arabic,fontSize=16.sp),bodyMedium=default.bodyMedium.copy(fontFamily=Arabic,fontSize=14.sp),bodySmall=default.bodySmall.copy(fontFamily=Arabic),labelLarge=default.labelLarge.copy(fontFamily=Arabic),labelMedium=default.labelMedium.copy(fontFamily=Arabic),labelSmall=default.labelSmall.copy(fontFamily=Arabic))
@Composable fun ShoppingListTheme(darkTheme:Boolean=isSystemInDarkTheme(),content:@Composable ()->Unit){MaterialTheme(colorScheme=if(darkTheme)Dark else Light,typography=type,content=content)}

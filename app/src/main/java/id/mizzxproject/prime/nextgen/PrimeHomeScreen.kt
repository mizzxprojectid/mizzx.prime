package id.mizzxproject.prime.nextgen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.ui.Pal
import id.mizzxproject.prime.ui.PrimaryButton
import kotlinx.coroutines.delay

@Composable
fun PrimeHomeScreen(onEnter: () -> Unit) {
    var entering by remember { mutableStateOf(false) }
    var showLogo by remember { mutableStateOf(true) }
    val scale by animateFloatAsState(if (entering) 1.18f else 1f, tween(900, easing = FastOutSlowInEasing), label = "prime-logo-scale")

    LaunchedEffect(entering) {
        if (entering) {
            delay(1650)
            onEnter()
        }
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF080B12), Color(0xFF111827), Color(0xFF050609)))),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(116.dp).scale(scale).background(Color(0xFF20202A), CircleShape), contentAlignment = Alignment.Center) {
                Text("M", color = Color(0xFFE4C78C), fontSize = 68.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
            }
            Text("MIZZX PRIME", color = Color(0xFFE4C78C), fontSize = 26.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("NEXTGEN PERFORMANCE EXPERIENCE", color = Color(0xFFB9B5AC), fontSize = 10.sp, letterSpacing = 2.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            AnimatedVisibility(!entering) {
                PrimaryButton("LAUNCH", Modifier.fillMaxWidth()) { entering = true }
            }
            AnimatedVisibility(entering) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("INITIALIZING PRIME NEXTGEN", color = Color(0xFFE4C78C), fontSize = 12.sp, letterSpacing = 1.5.sp)
                    Text("Preparing your gaming space…", color = Color(0xFFB9B5AC), fontSize = 12.sp)
                }
            }
        }
        Text("MIZZXPROJECT.ID  •  VVIP PERFORMANCE", Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp), color = Color(0xFF77736B), fontSize = 9.sp, letterSpacing = 1.2.sp)
    }
}

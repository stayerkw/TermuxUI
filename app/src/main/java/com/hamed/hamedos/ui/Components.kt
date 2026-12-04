package com.hamed.hamedos.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.R
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens

/** Card surface used across screens (identity: fill #121B21, border #22313B, radius 16dp). */
@Composable
fun HosCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HosDimens.RadiusCard),
        color = HosColors.Surface,
        border = BorderStroke(1.dp, HosColors.Border),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Home quick-access tile with a two-tone identity icon. */
@Composable
fun QuickTile(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(HosDimens.RadiusCard),
        color = HosColors.Surface,
        border = BorderStroke(1.dp, HosColors.Border),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(28.dp))
            Text(label, color = HosColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Simple top bar with a back arrow that points the right way in RTL and LTR. */
@Composable
fun HosTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(HosDimens.TouchMin)) {
            // ic_arrow_back is autoMirrored, so it flips by itself in RTL.
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.nav_back),
                tint = HosColors.TextPrimary,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(title, color = HosColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Screen for features that arrive in later phases — says so plainly. */
@Composable
fun PlaceholderBody(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier.padding(HosDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HosCard {
            Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(40.dp))
            Text(title, color = HosColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = HosColors.TextSecondary, fontSize = 14.sp, lineHeight = 22.sp)
            Surface(color = HosColors.SurfaceElevated, shape = RoundedCornerShape(50)) {
                Text(
                    stringResource(R.string.coming_later),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = HosColors.Warning,
                    fontSize = 12.sp,
                )
            }
            extra()
        }
    }
}

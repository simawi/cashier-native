package com.moaz.cashier.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moaz.cashier.data.BusinessTypes
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.tr

/**
 * Business-type picker (pharmacy / grocery / cafe / clothing /
 * general), shared by manager-setup onboarding and Settings.
 * Labels are Arabic source strings translated through tr().
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessTypeSelector(
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BusinessTypes.ALL.forEach { preset ->
            FilterChip(
                shape = RoundedCornerShape(MzRadius.pill),
                modifier = Modifier.heightIn(min = 48.dp),
                selected = selectedId == preset.id,
                onClick = { onSelect(preset.id) },
                label = { Text(tr(preset.labelAr)) }
            )
        }
    }
}

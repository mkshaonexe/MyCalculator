package com.my.calculator.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.calculator.core.model.CONST_VALUES

private data class Constant(val number: Int, val symbol: String, val name: String, val unit: String)

/** Same order and numbers as the CONST key (01–40). */
private val CONSTANTS = listOf(
    "mp|Proton mass|kg", "mn|Neutron mass|kg", "me|Electron mass|kg", "mμ|Muon mass|kg",
    "a₀|Bohr radius|m", "h|Planck constant|J s", "μN|Nuclear magneton|J/T", "μB|Bohr magneton|J/T",
    "ħ|Reduced Planck constant|J s", "α|Fine-structure constant|", "re|Classical electron radius|m",
    "λc|Compton wavelength|m", "γp|Proton gyromagnetic ratio|1/(s T)", "λCp|Proton Compton wavelength|m",
    "λCn|Neutron Compton wavelength|m", "R∞|Rydberg constant|1/m", "u|Atomic mass unit|kg",
    "μp|Proton magnetic moment|J/T", "μe|Electron magnetic moment|J/T", "μn|Neutron magnetic moment|J/T",
    "μμ|Muon magnetic moment|J/T", "F|Faraday constant|C/mol", "e|Electron charge|C",
    "NA|Avogadro number|1/mol", "k|Boltzmann constant|J/K", "Vm|Molar volume (STP)|m³/mol",
    "R|Gas constant|J/(mol K)", "c₀|Speed of light|m/s", "c₁|First radiation constant|W m²",
    "c₂|Second radiation constant|m K", "σ|Stefan-Boltzmann constant|W/(m² K⁴)",
    "ε₀|Permittivity of vacuum|F/m", "μ₀|Permeability of vacuum|N/A²", "Φ₀|Magnetic flux quantum|Wb",
    "g|Acceleration of gravity|m/s²", "G₀|Conductance quantum|S", "Z₀|Impedance of vacuum|Ω",
    "t|0 °C in kelvin|K", "G|Gravitational constant|N m²/kg²", "atm|Standard atmosphere|Pa"
).mapIndexed { i, row ->
    val (symbol, name, unit) = row.split("|")
    Constant(i + 1, symbol, name, unit)
}

@Composable
fun ConstantsSheet(tools: ToolContext, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val matches = CONSTANTS.filter {
        search.isBlank() || it.name.contains(search, true) || it.symbol.contains(search, true)
    }
    ToolDialog("Constants", onDismiss) {
        Field(search, { search = it }, "Search (Planck, Avogadro, g …)")
        Note("Tap a constant to put it into your calculation.")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            matches.forEach { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardBg)
                        .clickable { onPick(c.number) }
                        .padding(10.dp)
                ) {
                    Text("%02d".format(c.number), color = TextMuted, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                    Text(c.symbol, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.width(40.dp))
                    Column {
                        Text(c.name, color = TextPrimary, fontSize = 14.sp)
                        Text("${tools.show(CONST_VALUES[c.number - 1])} ${c.unit}", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

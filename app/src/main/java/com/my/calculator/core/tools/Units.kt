package com.my.calculator.core.tools

/** Unit conversion; factors are the size of one unit in the base unit of its group. */
object Units {

    data class Unit_(val name: String, val factor: Double, val offset: Double = 0.0)

    val GROUPS: List<Pair<String, List<Unit_>>> = listOf(
        "Length" to listOf(
            Unit_("m", 1.0), Unit_("km", 1000.0), Unit_("cm", 0.01), Unit_("mm", 0.001),
            Unit_("µm", 1e-6), Unit_("nm", 1e-9), Unit_("Å", 1e-10), Unit_("inch", 0.0254),
            Unit_("ft", 0.3048), Unit_("mile", 1609.344)
        ),
        "Mass" to listOf(
            Unit_("kg", 1.0), Unit_("g", 0.001), Unit_("mg", 1e-6), Unit_("tonne", 1000.0),
            Unit_("lb", 0.45359237), Unit_("maund (মণ)", 37.3242), Unit_("seer (সের)", 0.93310),
            Unit_("tola (ভরি)", 0.01166375)
        ),
        "Area" to listOf(
            Unit_("m²", 1.0), Unit_("cm²", 1e-4), Unit_("km²", 1e6), Unit_("hectare", 10_000.0),
            Unit_("acre", 4046.8564224), Unit_("decimal (শতাংশ)", 40.468564224), Unit_("katha (কাঠা)", 66.89),
            Unit_("bigha (বিঘা)", 1337.8), Unit_("ft²", 0.09290304)
        ),
        "Volume" to listOf(
            Unit_("L", 1.0), Unit_("mL", 0.001), Unit_("cm³", 0.001), Unit_("m³", 1000.0),
            Unit_("dm³", 1.0), Unit_("gallon (US)", 3.785411784)
        ),
        "Time" to listOf(
            Unit_("s", 1.0), Unit_("ms", 0.001), Unit_("min", 60.0), Unit_("h", 3600.0),
            Unit_("day", 86400.0), Unit_("year", 31_557_600.0)
        ),
        "Speed" to listOf(
            Unit_("m/s", 1.0), Unit_("km/h", 1.0 / 3.6), Unit_("mph", 0.44704), Unit_("knot", 0.514444)
        ),
        "Temperature" to listOf(
            Unit_("°C", 1.0, 273.15), Unit_("K", 1.0), Unit_("°F", 5.0 / 9.0, 459.67)
        ),
        "Pressure" to listOf(
            Unit_("Pa", 1.0), Unit_("kPa", 1000.0), Unit_("atm", 101_325.0), Unit_("bar", 100_000.0),
            Unit_("mmHg", 133.322387415)
        ),
        "Energy" to listOf(
            Unit_("J", 1.0), Unit_("kJ", 1000.0), Unit_("cal", 4.184), Unit_("kcal", 4184.0),
            Unit_("kWh", 3_600_000.0), Unit_("eV", 1.602176634e-19)
        )
    )

    /** For temperature the offset is added before scaling: K = (value + offset) × factor. */
    fun convert(value: Double, from: Unit_, to: Unit_): Double =
        (value + from.offset) * from.factor / to.factor - to.offset
}

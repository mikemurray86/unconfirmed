package app.unconfirmed.shared

/** Each state's capital, which stands in for the whole state when the game needs its daylight and weather. */
val STATE_CAPITALS: Map<String, GeoPoint> = mapOf(
    "AL" to GeoPoint(32.38, -86.30),
    "AK" to GeoPoint(58.30, -134.42),
    "AZ" to GeoPoint(33.45, -112.07),
    "AR" to GeoPoint(34.75, -92.29),
    "CA" to GeoPoint(38.58, -121.49),
    "CO" to GeoPoint(39.74, -104.98),
    "CT" to GeoPoint(41.76, -72.68),
    "DE" to GeoPoint(39.16, -75.52),
    "FL" to GeoPoint(30.44, -84.28),
    "GA" to GeoPoint(33.75, -84.39),
    "HI" to GeoPoint(21.31, -157.86),
    "ID" to GeoPoint(43.62, -116.20),
    "IL" to GeoPoint(39.80, -89.65),
    "IN" to GeoPoint(39.77, -86.16),
    "IA" to GeoPoint(41.59, -93.60),
    "KS" to GeoPoint(39.05, -95.68),
    "KY" to GeoPoint(38.19, -84.87),
    "LA" to GeoPoint(30.46, -91.19),
    "ME" to GeoPoint(44.31, -69.78),
    "MD" to GeoPoint(38.98, -76.49),
    "MA" to GeoPoint(42.36, -71.06),
    "MI" to GeoPoint(42.73, -84.56),
    "MN" to GeoPoint(44.96, -93.10),
    "MS" to GeoPoint(32.30, -90.18),
    "MO" to GeoPoint(38.58, -92.17),
    "MT" to GeoPoint(46.59, -112.02),
    "NE" to GeoPoint(40.81, -96.70),
    "NV" to GeoPoint(39.16, -119.77),
    "NH" to GeoPoint(43.21, -71.54),
    "NJ" to GeoPoint(40.22, -74.77),
    "NM" to GeoPoint(35.68, -105.94),
    "NY" to GeoPoint(42.65, -73.76),
    "NC" to GeoPoint(35.78, -78.64),
    "ND" to GeoPoint(46.82, -100.78),
    "OH" to GeoPoint(39.96, -83.00),
    "OK" to GeoPoint(35.49, -97.50),
    "OR" to GeoPoint(44.94, -123.03),
    "PA" to GeoPoint(40.26, -76.88),
    "RI" to GeoPoint(41.83, -71.41),
    "SC" to GeoPoint(34.00, -81.03),
    "SD" to GeoPoint(44.37, -100.35),
    "TN" to GeoPoint(36.17, -86.78),
    "TX" to GeoPoint(30.27, -97.74),
    "UT" to GeoPoint(40.78, -111.89),
    "VT" to GeoPoint(44.26, -72.58),
    "VA" to GeoPoint(37.54, -77.43),
    "WA" to GeoPoint(47.04, -122.90),
    "WV" to GeoPoint(38.34, -81.61),
    "WI" to GeoPoint(43.07, -89.38),
    "WY" to GeoPoint(41.14, -104.82),
)

/**
 * Whose sky a case opened in [caseState] is under, for its daylight and weather. That's [here], where the player
 * really is, unless they're a [traveler] on a case from a state other than [homeState]: then it's
 * that state's capital, so the sky matches the place they're reading about.
 */
fun skyPoint(caseState: String, homeState: String?, traveler: Boolean, here: GeoPoint?): GeoPoint? =
    if (traveler && caseState != homeState) STATE_CAPITALS[caseState] ?: here else here

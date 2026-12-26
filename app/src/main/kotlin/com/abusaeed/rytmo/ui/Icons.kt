package com.abusaeed.rytmo.ui

/** Every icon in the app, drawn on a 24 by 24 grid as layers that each move in their own way. */
object Glyph {
    val TODAY = Art(
        Layer("M7.5 18a4.500 4.500 0 0 1 9 0z", Style.SOFT, Motion(Move.SHIFT, 3200, dy = -1.2f)),
        Layer("M2.500 18h19M6 21h12", Style.LINE),
        Layer("M12 10V7", Style.LINE, Motion(Move.BLINK, 2000, amount = 0.3f)),
        Layer("M6.500 12.500l-2-2", Style.LINE, Motion(Move.BLINK, 2000, amount = 0.3f, phase = 0.33f)),
        Layer("M17.500 12.500l2-2", Style.LINE, Motion(Move.BLINK, 2000, amount = 0.3f, phase = 0.66f)),
    )
    val SLEEP = Art(
        Layer("M19 14.8A8 8 0 1 1 9.2 5a6.6 6.6 0 0 0 9.8 9.800z", Style.SOFT, Motion(Move.SWING, 4200, amount = 7f)),
        Layer("M17 3l.8 2.2L20 6l-2.2.8L17 9l-.8-2.200L14 6l2.200-.8z", Style.FILL, Motion(Move.BLINK, 1800, amount = 0.1f)),
        Layer("M20.5 9.500l.5 1 1 .5-1 .5-.5 1-.5-1-1-.5 1-.500z", Style.FILL, Motion(Move.BLINK, 1800, amount = 0.1f, phase = 0.5f)),
    )
    val BODY = Art(
        Layer("M8.8 6a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0z", Style.SOFT),
        Layer("M4.500 21v-2.500a7.500 6.500 0 0 1 15 0V21", Style.LINE),
        Layer("M12 20.5s-2.8-1.700-2.8-3.6a1.450 1.450 0 0 1 2.8-.600a1.450 1.450 0 0 1 2.800.6c0 1.900-2.800 3.600-2.800 3.600z", Style.FILL, Motion(Move.BEAT, 1100, amount = 0.35f, x = 12f, y = 17.8f)),
    )
    val ACTIVITY = Art(
        Layer("M13.5 4.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.SOFT),
        Layer("M13.500 8.500L11 13.500", Style.LINE),
        Layer("M11 13.500l3.800 2.500-1.3 5", Style.LINE, Motion(Move.SWING, 900, amount = 22f, x = 11f, y = 13.5f)),
        Layer("M11 13.500l-2.500 3.800H4.500", Style.LINE, Motion(Move.SWING, 900, amount = 22f, x = 11f, y = 13.5f, phase = 0.5f)),
        Layer("M13.500 8.500l2.5 3 3.500.3", Style.LINE, Motion(Move.SWING, 900, amount = 24f, x = 13.5f, y = 8.5f, phase = 0.5f)),
        Layer("M13.500 8.500L9.500 8 7.500 11", Style.LINE, Motion(Move.SWING, 900, amount = 24f, x = 13.5f, y = 8.5f)),
    )
    val INSIGHTS = Art(
        Layer("M3.500 16h3v5h-3z", Style.SOFT, Motion(Move.GROW, 2600, amount = 0.35f, x = 5f, y = 21f)),
        Layer("M10.500 13h3v8h-3z", Style.SOFT, Motion(Move.GROW, 2600, amount = 0.35f, x = 12f, y = 21f, phase = 0.15f)),
        Layer("M17.500 10h3v11h-3z", Style.SOFT, Motion(Move.GROW, 2600, amount = 0.35f, x = 19f, y = 21f, phase = 0.3f)),
        Layer("M3.500 10.500l5.500-4.500 4 2.500L20 3M16 3h4v4", Style.LINE, Motion(Move.DRAW, 2600)),
    )
    val HEART = Art(
        Layer("M12 20S3.5 14.6 3.5 8.8A4.4 4.4 0 0 1 12 7a4.4 4.4 0 0 1 8.500 1.8C20.5 14.6 12 20 12 20z", Style.FINE, Motion(Move.ECHO, 1000, amount = 0.4f)),
        Layer("M12 20S3.5 14.6 3.5 8.8A4.4 4.4 0 0 1 12 7a4.4 4.4 0 0 1 8.500 1.8C20.5 14.6 12 20 12 20z", Style.SOFT, Motion(Move.BEAT, 1000, amount = 0.14f)),
        Layer("M6 11.500h3l1.3-2.500 2.400 5 1.300-2.500h4", Style.LINE, Motion(Move.DRAW, 2000)),
    )
    val HRV = Art(
        Layer("M2 12h2.500L6 8l2 8 1.500-4H12l1.500-7 2 14 1.500-7h5", Style.LINE, Motion(Move.DRAW, 2400)),
        Layer("M2 21h3M9 21h5M17 21h2", Style.FINE, Motion(Move.BLINK, 1200, amount = 0.25f)),
    )
    val SPO2 = Art(
        Layer("M12 2.500S5 10.500 5 15a7 7 0 0 0 14 0c0-4.500-7-12.500-7-12.500z", Style.SOFT),
        Layer("M8.1 16a1.9 1.9 0 1 0 3.8 0a1.9 1.9 0 1 0 -3.8 0z", Style.LINE, Motion(Move.RISE, 2200, dy = -6f)),
        Layer("M13.1 17a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0z", Style.FINE, Motion(Move.RISE, 2200, phase = 0.45f, dy = -7f)),
    )
    val STRESS = Art(
        Layer("M3.500 18a8.500 8.500 0 0 1 17 0z", Style.SOFT),
        Layer("M6 16l1.3.7M8 12.500l1 1.200M12 11v1.500M16 12.500l-1 1.200M18 16l-1.300.7", Style.FINE),
        Layer("M12 18l0-7.500", Style.LINE, Motion(Move.SWING, 3000, amount = 55f, x = 12f, y = 18f)),
        Layer("M10.4 18a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z", Style.FILL),
    )
    val SCORE = Art(
        Layer("M12 3a9 9 0 0 1 8.6 6.4", Style.LINE, Motion(Move.BLINK, 2400, amount = 0.2f)),
        Layer("M21 12a9 9 0 0 1-6.300 8.600", Style.LINE, Motion(Move.BLINK, 2400, amount = 0.2f, phase = 0.75f)),
        Layer("M12 21a9 9 0 0 1-8.6-6.4", Style.LINE, Motion(Move.BLINK, 2400, amount = 0.2f, phase = 0.5f)),
        Layer("M3 12a9 9 0 0 1 6.300-8.600", Style.LINE, Motion(Move.BLINK, 2400, amount = 0.2f, phase = 0.25f)),
        Layer("M12 8l1.2 2.800L16 12l-2.800 1.200L12 16l-1.200-2.8L8 12l2.800-1.200z", Style.FILL, Motion(Move.PULSE, 2400, amount = 0.2f)),
    )
    val LOAD = Art(
        Layer("M6 12h12", Style.LINE, Motion(Move.SHIFT, 1600, dy = -3.2f)),
        Layer("M4 7h3v10H4z", Style.SOFT, Motion(Move.SHIFT, 1600, dy = -3.2f)),
        Layer("M17 7h3v10h-3z", Style.SOFT, Motion(Move.SHIFT, 1600, dy = -3.2f)),
        Layer("M2 10v4M22 10v4", Style.LINE, Motion(Move.SHIFT, 1600, dy = -3.2f)),
        Layer("M6 21.500h12", Style.FINE, Motion(Move.BLINK, 1600, amount = 0.2f)),
    )
    val CALORIES = Art(
        Layer("M12.500 2c1 4 6 6 6 11.500a6.500 7 0 0 1-13 0c0-3 2-5 3-6 0 2 1 3 2 3 2-2 0-5 2-8.500z", Style.SOFT, Motion(Move.GROW, 900, amount = 0.26f, x = 12f, y = 21f)),
        Layer("M12 12.500c.5 2 3 3 3 5.200a3 3 0 0 1-6 0c0-1.700 2-2.700 3-5.200z", Style.FILL, Motion(Move.GROW, 520, amount = 0.4f, x = 12f, y = 20.5f)),
    )
    val STEPS = Art(
        Layer("M7.500 3c1.800 0 3 1.700 3 4.200 0 2-.8 3.800-1 5.300H6.200c-.3-1.500-1.700-3.200-1.700-5.500C4.500 4.500 5.700 3 7.500 3zM6.300 14h3.400v1.300a1.700 1.700 0 0 1-3.400 0z", Style.FILL, Motion(Move.BLINK, 1400, amount = 0.2f)),
        Layer("M16.500 8c1.8 0 3 1.500 3 4 0 2.300-1.400 4-1.7 5.500h-3.3c-.2-1.500-1-3.300-1-5.300 0-2.500 1.200-4.200 3-4.200zM14.300 19h3.400v1.300a1.700 1.700 0 0 1-3.400 0z", Style.FILL, Motion(Move.BLINK, 1400, amount = 0.2f, phase = 0.5f)),
    )
    val DISTANCE = Art(
        Layer("M3 21c3 0 3-3 6-3s3 2 6 2 4-1 6-1", Style.LINE, Motion(Move.DRAW, 2200)),
        Layer("M13 14.500s-5-4.300-5-7.800a5 5 0 0 1 10 0c0 3.500-5 7.800-5 7.800z", Style.SOFT, Motion(Move.SHIFT, 1300, dy = -1.5f)),
        Layer("M11.3 6.8a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0z", Style.FILL, Motion(Move.SHIFT, 1300, dy = -1.5f)),
    )
    val ZONES = Art(
        Layer("M3 17h3v4H3z", Style.SOFT, Motion(Move.BLINK, 2000, amount = 0.25f)),
        Layer("M8 13h3v8H8z", Style.SOFT, Motion(Move.BLINK, 2000, amount = 0.25f, phase = 0.8f)),
        Layer("M13 9h3v12h-3z", Style.SOFT, Motion(Move.BLINK, 2000, amount = 0.25f, phase = 0.6f)),
        Layer("M18 4h3v17h-3z", Style.SOFT, Motion(Move.BLINK, 2000, amount = 0.25f, phase = 0.4f)),
    )
    val FITNESS = Art(
        Layer("M4 13.5a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z", Style.SOFT),
        Layer("M10 2.500h4M12 2.500v3M18.500 7l1.5-1.500", Style.LINE),
        Layer("M12 13.500V8", Style.LINE, Motion(Move.SPIN, 2400, x = 12f, y = 13.5f)),
        Layer("M10.6 13.5a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0 -2.8 0z", Style.FILL),
    )
    val BREATHE = Art(
        Layer("M12 3v8M12 8l-2 3M12 8l2 3", Style.LINE),
        Layer("M10 8.500c-3 0-6.5 5-6.500 9.500 0 2 .8 3 2.300 3C8 21 10 20 10 17.500z", Style.SOFT, Motion(Move.PULSE, 4000, amount = 0.14f, x = 10f, y = 13f)),
        Layer("M14 8.500c3 0 6.500 5 6.500 9.500 0 2-.8 3-2.300 3C16 21 14 20 14 17.500z", Style.SOFT, Motion(Move.PULSE, 4000, amount = 0.14f, x = 14f, y = 13f)),
    )
    val WATER = Art(
        Layer("M-8 13q3-2.200 6 0t6 0t6 0t6 0t6 0t6 0v11H-8z", Style.FILL, Motion(Move.SLIDE, 1600, dx = 12f)),
        Layer("M5 3h14l-2 18H7z", Style.LINE),
        clip = "M5 3h14l-2 18H7z",
    )
    val CYCLE = Art(
        Layer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z", Style.FINE),
        Layer("M12 7s-4 4.500-4 7a4 4 0 0 0 8 0c0-2.500-4-7-4-7z", Style.SOFT, Motion(Move.PULSE, 2000, amount = 0.08f)),
        Layer("M10 3a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.FILL, Motion(Move.SPIN, 6000)),
    )
    val ENERGY = Art(
        Layer("M4 7h13a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2zM22 10.500v3", Style.LINE),
        Layer("M5 10h2.500v4H5z", Style.FILL, Motion(Move.STEP, 2400)),
        Layer("M9.200 10h2.500v4H9.200z", Style.FILL, Motion(Move.STEP, 2400, phase = 0.22f)),
        Layer("M13.400 10h2.500v4h-2.500z", Style.FILL, Motion(Move.STEP, 2400, phase = 0.44f)),
    )
    val RESILIENCE = Art(
        Layer("M12 21v-10", Style.LINE, Motion(Move.DRAW, 3000)),
        Layer("M12 13C7 13 4 10.500 4 6c5 0 8 2.500 8 7z", Style.SOFT, Motion(Move.SWING, 3000, amount = 8f, x = 12f, y = 13f)),
        Layer("M12 11c0-4.500 3-7.500 8-7.500 0 5-3 7.500-8 7.500z", Style.SOFT, Motion(Move.SWING, 3000, amount = 8f, x = 12f, y = 11f, phase = 0.5f)),
        Layer("M6 21h12", Style.LINE),
    )
    val WINDDOWN = Art(
        Layer("M4.500 10h12v5.500a5 5 0 0 1-5 5h-2a5 5 0 0 1-5-5z", Style.SOFT),
        Layer("M16.500 12h1.3a2.500 2.500 0 0 1 0 5h-1.600", Style.LINE),
        Layer("M8 7.500c-1.5-1.500 1.500-2.500 0-4.500", Style.LINE, Motion(Move.RISE, 2000, dy = -2f)),
        Layer("M12.500 7.500c-1.5-1.500 1.500-2.500 0-4.500", Style.LINE, Motion(Move.RISE, 2000, phase = 0.5f, dy = -2f)),
    )
    val INBED = Art(
        Layer("M3 7v14M3 17h18v4M21 17v-3a3 3 0 0 0-3-3h-7v6", Style.LINE),
        Layer("M5 13a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.SOFT),
        Layer("M13 5.500h3l-3 3.500h3", Style.LINE, Motion(Move.RISE, 2400, dx = 2f, dy = -3f)),
        Layer("M17.500 2.500h2.500l-2.500 3h2.500", Style.FINE, Motion(Move.RISE, 2400, phase = 0.5f, dx = 2f, dy = -3f)),
    )
    val WAKE = Art(
        Layer("M5 13a7 7 0 1 0 14 0a7 7 0 1 0 -14 0z", Style.SOFT, Motion(Move.RING, 1600, amount = 9f)),
        Layer("M12 9.500V13l2.500 1.500", Style.LINE, Motion(Move.RING, 1600, amount = 9f)),
        Layer("M3.500 7L7 3.500M20.500 7L17 3.500M7 19l-2 2.500M17 19l2 2.500", Style.LINE, Motion(Move.RING, 1600, amount = 9f)),
    )
    val CLOCK = Art(
        Layer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z", Style.SOFT),
        Layer("M12 12V6.500", Style.LINE, Motion(Move.SPIN, 3000)),
        Layer("M12 12h3.500", Style.LINE, Motion(Move.SPIN, 18000)),
        Layer("M10.7 12a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z", Style.FILL),
    )
    val JOURNAL = Art(
        Layer("M4 3h11v18H4z", Style.SOFT),
        Layer("M7 8h5M7 12h5M7 16h3", Style.LINE, Motion(Move.DRAW, 2600)),
        Layer("M20.500 7.500l-6.500 8-.8 3 2.800-1.400 6.500-8z", Style.SOFT, Motion(Move.SHIFT, 900, dx = -1.2f, dy = 0.6f)),
    )
    val BAND = Art(
        Layer("M8.500 7l.8-4.500h5.400L15.500 7M8.500 17l.8 4.500h5.400l.8-4.500", Style.LINE),
        Layer("M9 7h6a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z", Style.SOFT),
        Layer("M10.3 12a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0z", Style.FILL, Motion(Move.PULSE, 1200, amount = 0.45f)),
        Layer("M19.500 9.500a4 4 0 0 1 0 5M4.500 9.500a4 4 0 0 0 0 5", Style.FINE, Motion(Move.ECHO, 1200, amount = 0.25f)),
    )
    val EXPERIMENT = Art(
        Layer("M9 3h6M10 3v6l-5.500 9.500A1.700 1.700 0 0 0 6 21h12a1.700 1.700 0 0 0 1.500-2.500L14 9V3", Style.LINE),
        Layer("M7.600 15h8.8l2.300 4.200-.7.800H6l-.7-.800z", Style.SOFT),
        Layer("M9.4 17a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z", Style.FILL, Motion(Move.RISE, 1800, dy = -8f)),
        Layer("M12.7 18a0.8 0.8 0 1 0 1.6 0a0.8 0.8 0 1 0 -1.6 0z", Style.FILL, Motion(Move.RISE, 1800, phase = 0.5f, dy = -9f)),
    )
    val COMPARE = Art(
        Layer("M12 4v16M7 21h10", Style.LINE),
        Layer("M4 7h16", Style.LINE, Motion(Move.SWING, 3000, amount = 11f, x = 12f, y = 7f)),
        Layer("M2 14a3 3 0 0 0 6 0zM5 8.500L2.500 14M5 8.500L7.500 14", Style.SOFT, Motion(Move.SHIFT, 3000, dy = -1.5f)),
        Layer("M16 14a3 3 0 0 0 6 0zM19 8.500L16.500 14M19 8.500l2.500 5.500", Style.SOFT, Motion(Move.SHIFT, 3000, dy = 1.5f)),
        Layer("M10.5 4a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0z", Style.FILL),
    )
    val TREND = Art(
        Layer("M3 3v18h18", Style.LINE),
        Layer("M6 16l4-5 3.500 3L20 6", Style.LINE, Motion(Move.DRAW, 2400)),
        Layer("M18 6a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.FILL, Motion(Move.PULSE, 1200, amount = 0.35f, x = 20f, y = 6f)),
    )
    val REPORT = Art(
        Layer("M6 2.500h8l5 5V21.500H6z", Style.SOFT),
        Layer("M14 2.500v5h5", Style.LINE),
        Layer("M9 12h7M9 15.500h7M9 19h4", Style.LINE, Motion(Move.DRAW, 2600)),
    )
    val COACH = Art(
        Layer("M10 3l2 6.500L18.500 12 12 14l-2 6.500L8 14l-6-2 6-2.500z", Style.SOFT, Motion(Move.SWING, 3600, amount = 14f, x = 10f, y = 12f)),
        Layer("M18.500 2.500l1 2.500 2.500 1-2.500 1-1 2.500-1-2.500L15 6l2.500-1z", Style.FILL, Motion(Move.PULSE, 1500, amount = 0.3f, x = 18.5f, y = 6f)),
        Layer("M17.7 18.5a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z", Style.FILL, Motion(Move.BLINK, 1500, amount = 0.1f, phase = 0.5f)),
    )
    val USUAL = Art(
        Layer("M3 6.5h18M3 17.5h18", Style.FINE),
        Layer("M3 9h18v6H3z", Style.SOFT),
        Layer("M9.8 12a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0z", Style.FILL, Motion(Move.SHIFT, 2600, dx = 6f)),
        Layer("M6 21h2M11 21h2M16 21h2", Style.FINE, Motion(Move.BLINK, 1800, amount = 0.25f)),
    )
    val LINK = Art(
        Layer("M3 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z", Style.SOFT, Motion(Move.SHIFT, 2800, dx = 1.4f)),
        Layer("M9 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z", Style.SOFT, Motion(Move.SHIFT, 2800, dx = -1.4f)),
    )
    val FOOD = Art(
        Layer("M7 3v8M4 3v5a3 3 0 0 0 6 0V3M7 11v10", Style.LINE, Motion(Move.SWING, 1800, amount = 9f, x = 7f, y = 12f)),
        Layer("M17 3c-2 1-3 4-3 8h3v10", Style.LINE, Motion(Move.SWING, 1800, amount = 9f, x = 17f, y = 12f, phase = 0.5f)),
    )
    val PHONE = Art(
        Layer("M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2z", Style.SOFT),
        Layer("M11 18h2", Style.LINE),
        Layer("M9 8h6M9 11h4", Style.FINE, Motion(Move.BLINK, 1400, amount = 0.15f)),
    )
    val FACE = Art(
        Layer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z", Style.SOFT),
        Layer("M7.9 10a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z", Style.FILL),
        Layer("M13.9 10a1.1 1.1 0 1 0 2.2 0a1.1 1.1 0 1 0 -2.2 0z", Style.FILL),
        Layer("M8.5 16c2-2.5 5-2.5 7 0", Style.LINE, Motion(Move.SHIFT, 2400, dy = -0.6f)),
    )
    val CLOUD = Art(
        Layer("M7 18.500a4 4 0 0 1-.5-8A6 6 0 0 1 18 10a4.200 4.200 0 0 1-.5 8.500z", Style.SOFT),
    )
    val SAVE = Art(
        Layer("M12 3.500v11M7.500 10.500l4.500 4.500 4.500-4.500", Style.LINE),
        Layer("M4 15.500V20h16v-4.500", Style.LINE),
    )
    val RESTORE = Art(
        Layer("M12 15V4M7.500 8.500L12 4l4.500 4.500", Style.LINE),
        Layer("M4 15.500V20h16v-4.500", Style.LINE),
    )
    val LOCK = Art(
        Layer("M5.500 10.500h13v10h-13z", Style.SOFT),
        Layer("M8.500 10.500V8a3.500 3.500 0 0 1 7 0v2.500", Style.LINE),
        Layer("M12 14.500v2.500", Style.LINE),
    )
    val EYEOFF = Art(
        Layer("M3 12c2-4 5.500-6 9-6s7 2 9 6c-2 4-5.500 6-9 6s-7-2-9-6z", Style.LINE),
        Layer("M9.5 12a2.5 2.5 0 1 0 5.0 0a2.5 2.5 0 1 0 -5.0 0z", Style.LINE),
        Layer("M4 4l16 16", Style.LINE),
    )
    val TRASH = Art(
        Layer("M6.500 7l1 13.500h9l1-13.500z", Style.SOFT),
        Layer("M4 7h16M9 7V3.500h6V7", Style.LINE),
        Layer("M10 11v6M14 11v6", Style.LINE),
    )
    val SYNC = Art(
        Layer("M20 11a8 8 0 0 0-14.200-4M5.500 3v4.500H10", Style.LINE),
        Layer("M4 13a8 8 0 0 0 14.200 4M18.500 21v-4.500H14", Style.LINE),
    )
    val SUN = Art(
        Layer("M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", Style.SOFT),
        Layer("M12 2.500v2M12 19.500v2M2.500 12h2M19.500 12h2M5.300 5.300l1.400 1.400M17.300 17.300l1.400 1.400M18.700 5.300l-1.400 1.400M6.700 17.300l-1.400 1.400", Style.LINE),
    )
    val RULER = Art(
        Layer("M3.500 16.500l13-13 4 4-13 13z", Style.SOFT),
        Layer("M7.500 12.500l2 2M10.500 9.500l2 2M13.500 6.500l2 2", Style.LINE),
    )
    val WEIGHT = Art(
        Layer("M5.500 9h13l2 11.500h-17z", Style.SOFT),
        Layer("M9.500 9a3 3 0 1 1 5 0", Style.LINE),
        Layer("M12 13v3", Style.LINE),
    )
    val ROUTE = Art(
        Layer("M8 17.500h7.500a3 3 0 0 0 0-6h-7a3 3 0 0 1 0-6H16", Style.LINE),
        Layer("M4 17.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.LINE),
        Layer("M16 5.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", Style.LINE),
    )
    val CONTRAST = Art(
        Layer("M12 3a9 9 0 0 1 0 18z", Style.SOFT),
        Layer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z", Style.LINE),
    )
    val GLOBE = Art(
        Layer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z", Style.SOFT),
        Layer("M3 12h18", Style.LINE),
        Layer("M12 3c3.500 3 3.500 15 0 18", Style.LINE),
        Layer("M12 3c-3.500 3-3.500 15 0 18", Style.LINE),
    )
    val CALENDAR = Art(
        Layer("M4 5.500h16v4.500H4z", Style.SOFT),
        Layer("M4 5.500h16v15H4z", Style.LINE),
        Layer("M8 3v4M16 3v4", Style.LINE),
        Layer("M8 14h2M14 14h2M8 17.500h2", Style.LINE),
    )
    val SHIELD = Art(
        Layer("M12 2.500l8 3v6c0 5-3.500 8.500-8 10-4.500-1.500-8-5-8-10v-6z", Style.SOFT),
        Layer("M8.500 12l2.500 2.500 4.500-5", Style.LINE),
    )
    val SEARCH = Art(
        Layer("M4.0 10.5a6.5 6.5 0 1 0 13.0 0a6.5 6.5 0 1 0 -13.0 0z", Style.SOFT),
        Layer("M15.500 15.500L21 21", Style.LINE),
    )
    val PALETTE = Art(
        Layer("M12 3a9 9 0 1 0 0 18c1.5 0 2-1 1.5-2.200s.3-2.300 1.800-2.300H18a3 3 0 0 0 3-3c0-5.800-4-10.500-9-10.500z", Style.SOFT),
        Layer("M6.5 11a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", Style.LINE),
        Layer("M9.5 7.3a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", Style.LINE),
        Layer("M14 7.8a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", Style.LINE),
    )
}

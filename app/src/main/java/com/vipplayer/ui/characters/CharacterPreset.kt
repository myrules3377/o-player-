package com.vipplayer.ui.characters

data class CharacterPreset(
    val id: Int,
    val name: String,
    val category: String,
    val avatar: String,
    val pitch: Float,
    val tone: Float,
    val speed: Float,
    val description: String
)

/** 200 distinct locally-generated character identities; each profile has its own avatar glyph and DSP settings. */
val characterPresets: List<CharacterPreset> = buildList {
    val groups = listOf(
        Triple("Cute & Tiny", "🐣", "Bright, playful tone"), Triple("Bold & Deep", "🦁", "Warm, resonant tone"),
        Triple("Cartoon", "🎭", "Expressive, animated tone"), Triple("Fantasy", "🧙", "Mystical, airy tone"),
        Triple("Sci-Fi", "🤖", "Synthetic, futuristic tone"), Triple("Heroic", "🛡️", "Confident, energetic tone"),
        Triple("Calm & Wise", "🦉", "Gentle, measured tone"), Triple("AI Originals", "✨", "Stylized digital tone")
    )
    val glyphs = listOf("🐣","🐥","🐤","🐰","🐼","🐨","🐸","🦊","🐱","🐶","🐯","🦁","🐻","🐻‍❄️","🐮","🐷","🐵","🙈","🐙","🦄","🐲","🐉","🦋","🐝","🦉","🦅","🦇","🐺","🦖","🦕","👾","🤖","👽","🛸","🚀","🛰️","🌟","⭐","🌙","☀️","🔥","💧","❄️","🌈","⚡","🎃","🎭","🎨","🎸","🎧","🎤","🎹","🥁","🎺","🎻","🧸","🪄","🔮","🧙","🧚","🧛","🧜","🧝","🧞","🦸","🦹","🥷","🛡️","⚔️","👑","💎","🪐","🌍","🌋","🌵","🌴","🌳","🍀","🌻","🌹","🍄")
    val names = listOf("Pip","Mimi","Bubbles","Toto","Kiki","Nibbles","Doodle","Poppy","Mochi","Zuzu","Atlas","Titan","Bruno","Rex","Orion","Magnus","Cobalt","Vega","Bastion","Drake","Zing","Wobble","Fizz","Boing","Blinky","Gizmo","Pogo","Bloop","Tinker","Jelly","Astra","Nimbus","Rune","Echo","Sol","Luna","Ember","Myst","Nova","Zephyr","Unit","Pixel","Circuit","Byte","Glitch","Neon","Quantum","Vector","Pulse","Cosmo","Valor","Arrow","Blaze","Storm","Falcon","Comet","Flare","Knight","Dash","Rocket","Sage","Willow","River","Cedar","Mellow","Sonnet","Harbor","Olive","Cloud","Dawn","Synth","Prism","Aether","Vox","Halo","Kairo","Lyric","Mosaic","Tempo","Aural")
    repeat(200) { index ->
        val group = groups[index / 25]
        val name = names[index % names.size]
        add(CharacterPreset(index + 1, "$name ${index / names.size + 1}", group.first, glyphs[index % glyphs.size],
            (0.78f + (index % 9) * 0.055f).coerceIn(0.78f, 1.22f),
            (0.82f + (index % 7) * 0.06f).coerceIn(0.82f, 1.18f),
            (0.92f + (index % 5) * 0.04f).coerceIn(0.92f, 1.08f), group.third))
    }
}

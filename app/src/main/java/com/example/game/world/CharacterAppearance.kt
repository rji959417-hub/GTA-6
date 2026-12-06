package com.example.game.world

enum class BodyBuild {
  ROUND_CHUBBY,
  TALL_LEAN,
  ATHLETIC_TOON,
}

enum class HairStyle {
  BALD_FRINGE,
  SWOOP_TOP,
  ROUND_AFRO,
  CAP_HAT,
  SPIKY_CROWN,
  MOHAWK_NEON,
}

data class CharacterAppearance(
  val build: BodyBuild,
  val hairStyle: HairStyle,
  val skinColor: FloatArray,
  val tunicColor: FloatArray,
  val vestColor: FloatArray?,
  val pantsColor: FloatArray,
  val shoeColor: FloatArray,
  val hairColor: FloatArray,
  val hasMustache: Boolean = true,
  val hasRoundGlasses: Boolean = false,
  val brassButtons: Boolean = true,
  val headgearColor: FloatArray = hairColor,
)

object CartoonPresets {
  // Exact match to uploaded 3D turnaround sheet:
  // Bald top + black spiky side/back fringe, big nose, curled black handlebar mustache,
  // bright red rotund kurta, dark navy vest with brass buttons, mustard yellow pants, dark brown shoes.
  val PLAYER_HERO =
    CharacterAppearance(
      build = BodyBuild.ROUND_CHUBBY,
      hairStyle = HairStyle.BALD_FRINGE,
      skinColor = floatArrayOf(0.95f, 0.70f, 0.54f),
      tunicColor = floatArrayOf(0.86f, 0.10f, 0.11f),
      vestColor = floatArrayOf(0.08f, 0.11f, 0.28f),
      pantsColor = floatArrayOf(0.94f, 0.74f, 0.06f),
      shoeColor = floatArrayOf(0.22f, 0.13f, 0.08f),
      hairColor = floatArrayOf(0.08f, 0.07f, 0.08f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.14f, 0.34f, 0.78f),
    )

  // Tall lean bespectacled best-friend buddy
  val LEAN_BUDDY_BLUE =
    CharacterAppearance(
      build = BodyBuild.TALL_LEAN,
      hairStyle = HairStyle.SWOOP_TOP,
      skinColor = floatArrayOf(0.94f, 0.72f, 0.56f),
      tunicColor = floatArrayOf(0.14f, 0.54f, 0.90f),
      vestColor = floatArrayOf(0.92f, 0.94f, 0.98f),
      pantsColor = floatArrayOf(0.18f, 0.24f, 0.38f),
      shoeColor = floatArrayOf(0.88f, 0.90f, 0.94f),
      hairColor = floatArrayOf(0.10f, 0.08f, 0.08f),
      hasMustache = true,
      hasRoundGlasses = true,
      brassButtons = false,
      headgearColor = floatArrayOf(0.12f, 0.52f, 0.92f),
    )

  // Tall lean yellow-kurta buddy
  val LEAN_BUDDY_GOLD =
    CharacterAppearance(
      build = BodyBuild.TALL_LEAN,
      hairStyle = HairStyle.SWOOP_TOP,
      skinColor = floatArrayOf(0.90f, 0.66f, 0.48f),
      tunicColor = floatArrayOf(0.96f, 0.76f, 0.16f),
      vestColor = floatArrayOf(0.44f, 0.22f, 0.12f),
      pantsColor = floatArrayOf(0.22f, 0.20f, 0.24f),
      shoeColor = floatArrayOf(0.86f, 0.68f, 0.22f),
      hairColor = floatArrayOf(0.09f, 0.08f, 0.09f),
      hasMustache = false,
      hasRoundGlasses = true,
      brassButtons = true,
      headgearColor = floatArrayOf(0.94f, 0.72f, 0.16f),
    )

  // Jovial round emerald kurta uncle
  val CHUBBY_EMERALD =
    CharacterAppearance(
      build = BodyBuild.ROUND_CHUBBY,
      hairStyle = HairStyle.BALD_FRINGE,
      skinColor = floatArrayOf(0.92f, 0.68f, 0.50f),
      tunicColor = floatArrayOf(0.12f, 0.70f, 0.40f),
      vestColor = floatArrayOf(0.92f, 0.88f, 0.74f),
      pantsColor = floatArrayOf(0.16f, 0.26f, 0.20f),
      shoeColor = floatArrayOf(0.84f, 0.86f, 0.82f),
      hairColor = floatArrayOf(0.14f, 0.13f, 0.14f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.14f, 0.62f, 0.36f),
    )

  // Round saffron kurta neighbor
  val CHUBBY_SAFFRON =
    CharacterAppearance(
      build = BodyBuild.ROUND_CHUBBY,
      hairStyle = HairStyle.ROUND_AFRO,
      skinColor = floatArrayOf(0.86f, 0.61f, 0.45f),
      tunicColor = floatArrayOf(0.96f, 0.52f, 0.12f),
      vestColor = floatArrayOf(0.38f, 0.10f, 0.16f),
      pantsColor = floatArrayOf(0.20f, 0.24f, 0.36f),
      shoeColor = floatArrayOf(0.94f, 0.56f, 0.16f),
      hairColor = floatArrayOf(0.08f, 0.07f, 0.07f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.92f, 0.46f, 0.14f),
    )

  // Cartoon town inspector with cap & thick mustache
  val INSPECTOR_KHAKI =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.CAP_HAT,
      skinColor = floatArrayOf(0.92f, 0.68f, 0.52f),
      tunicColor = floatArrayOf(0.76f, 0.64f, 0.42f),
      vestColor = floatArrayOf(0.32f, 0.22f, 0.12f),
      pantsColor = floatArrayOf(0.42f, 0.34f, 0.22f),
      shoeColor = floatArrayOf(0.16f, 0.13f, 0.10f),
      hairColor = floatArrayOf(0.12f, 0.10f, 0.10f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.54f, 0.44f, 0.28f),
    )

  // Coral sunset resort neighbor
  val CHUBBY_CORAL =
    CharacterAppearance(
      build = BodyBuild.ROUND_CHUBBY,
      hairStyle = HairStyle.SWOOP_TOP,
      skinColor = floatArrayOf(0.94f, 0.70f, 0.54f),
      tunicColor = floatArrayOf(0.96f, 0.32f, 0.54f),
      vestColor = floatArrayOf(0.12f, 0.18f, 0.36f),
      pantsColor = floatArrayOf(0.22f, 0.20f, 0.30f),
      shoeColor = floatArrayOf(0.96f, 0.42f, 0.62f),
      hairColor = floatArrayOf(0.10f, 0.08f, 0.08f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.92f, 0.28f, 0.50f),
    )

  // Teal coastal captain / boardwalk buddy
  val COASTAL_CAPTAIN =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.CAP_HAT,
      skinColor = floatArrayOf(0.90f, 0.66f, 0.50f),
      tunicColor = floatArrayOf(0.14f, 0.74f, 0.78f),
      vestColor = floatArrayOf(0.10f, 0.15f, 0.32f),
      pantsColor = floatArrayOf(0.84f, 0.88f, 0.92f),
      shoeColor = floatArrayOf(0.18f, 0.20f, 0.26f),
      hairColor = floatArrayOf(0.12f, 0.10f, 0.10f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.12f, 0.64f, 0.72f),
    )

  // Royal purple & gold neighbor
  val CHUBBY_PURPLE =
    CharacterAppearance(
      build = BodyBuild.ROUND_CHUBBY,
      hairStyle = HairStyle.BALD_FRINGE,
      skinColor = floatArrayOf(0.93f, 0.69f, 0.52f),
      tunicColor = floatArrayOf(0.56f, 0.24f, 0.84f),
      vestColor = floatArrayOf(0.94f, 0.74f, 0.14f),
      pantsColor = floatArrayOf(0.22f, 0.16f, 0.34f),
      shoeColor = floatArrayOf(0.90f, 0.74f, 0.20f),
      hairColor = floatArrayOf(0.12f, 0.11f, 0.12f),
      hasMustache = true,
      hasRoundGlasses = true,
      brassButtons = true,
      headgearColor = floatArrayOf(0.48f, 0.20f, 0.78f),
    )

  // Crisp mint tropical stroller
  val ATHLETIC_MINT =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.ROUND_AFRO,
      skinColor = floatArrayOf(0.84f, 0.58f, 0.42f),
      tunicColor = floatArrayOf(0.22f, 0.86f, 0.62f),
      vestColor = floatArrayOf(0.12f, 0.28f, 0.26f),
      pantsColor = floatArrayOf(0.16f, 0.22f, 0.36f),
      shoeColor = floatArrayOf(0.92f, 0.92f, 0.94f),
      hairColor = floatArrayOf(0.08f, 0.07f, 0.07f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = false,
      headgearColor = floatArrayOf(0.18f, 0.78f, 0.58f),
    )

  // Tactical crimson assassin bot outfit
  val CRIMSON_ASSASSIN =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.SPIKY_CROWN,
      skinColor = floatArrayOf(0.91f, 0.68f, 0.52f),
      tunicColor = floatArrayOf(0.84f, 0.12f, 0.18f),
      vestColor = floatArrayOf(0.14f, 0.14f, 0.18f),
      pantsColor = floatArrayOf(0.14f, 0.14f, 0.18f),
      shoeColor = floatArrayOf(0.78f, 0.14f, 0.18f),
      hairColor = floatArrayOf(0.10f, 0.08f, 0.10f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = false,
      headgearColor = floatArrayOf(0.68f, 0.10f, 0.16f),
    )

  // Neon cyber shadow striker outfit
  val CYBER_SHADOW =
    CharacterAppearance(
      build = BodyBuild.TALL_LEAN,
      hairStyle = HairStyle.MOHAWK_NEON,
      skinColor = floatArrayOf(0.88f, 0.64f, 0.48f),
      tunicColor = floatArrayOf(0.14f, 0.18f, 0.28f),
      vestColor = floatArrayOf(0.16f, 0.88f, 0.96f),
      pantsColor = floatArrayOf(0.12f, 0.15f, 0.22f),
      shoeColor = floatArrayOf(0.16f, 0.88f, 0.96f),
      hairColor = floatArrayOf(0.12f, 0.12f, 0.16f),
      hasMustache = false,
      hasRoundGlasses = true,
      brassButtons = false,
      headgearColor = floatArrayOf(0.14f, 0.76f, 0.88f),
    )

  // Black & gold elite striker outfit
  val GOLD_STRIKER =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.SPIKY_CROWN,
      skinColor = floatArrayOf(0.92f, 0.69f, 0.52f),
      tunicColor = floatArrayOf(0.16f, 0.16f, 0.20f),
      vestColor = floatArrayOf(0.96f, 0.78f, 0.18f),
      pantsColor = floatArrayOf(0.20f, 0.18f, 0.22f),
      shoeColor = floatArrayOf(0.96f, 0.78f, 0.18f),
      hairColor = floatArrayOf(0.10f, 0.09f, 0.10f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.88f, 0.68f, 0.16f),
    )

  // Vivid orange-red street rusher outfit
  val BLAZE_RUNNER =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.SWOOP_TOP,
      skinColor = floatArrayOf(0.87f, 0.62f, 0.46f),
      tunicColor = floatArrayOf(0.96f, 0.40f, 0.10f),
      vestColor = floatArrayOf(0.96f, 0.86f, 0.20f),
      pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
      shoeColor = floatArrayOf(0.96f, 0.42f, 0.12f),
      hairColor = floatArrayOf(0.10f, 0.09f, 0.09f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = false,
      headgearColor = floatArrayOf(0.92f, 0.36f, 0.12f),
    )

  // Arctic frost white-cyan tactical commando
  val ARCTIC_COMMANDO =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.CAP_HAT,
      skinColor = floatArrayOf(0.94f, 0.73f, 0.58f),
      tunicColor = floatArrayOf(0.86f, 0.90f, 0.94f),
      vestColor = floatArrayOf(0.24f, 0.56f, 0.86f),
      pantsColor = floatArrayOf(0.74f, 0.80f, 0.86f),
      shoeColor = floatArrayOf(0.22f, 0.34f, 0.52f),
      hairColor = floatArrayOf(0.14f, 0.14f, 0.16f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = false,
      headgearColor = floatArrayOf(0.76f, 0.84f, 0.92f),
    )

  // Royal crimson-purple phantom outfit
  val ROYAL_PHANTOM =
    CharacterAppearance(
      build = BodyBuild.TALL_LEAN,
      hairStyle = HairStyle.MOHAWK_NEON,
      skinColor = floatArrayOf(0.90f, 0.66f, 0.50f),
      tunicColor = floatArrayOf(0.38f, 0.14f, 0.62f),
      vestColor = floatArrayOf(0.94f, 0.24f, 0.52f),
      pantsColor = floatArrayOf(0.16f, 0.12f, 0.24f),
      shoeColor = floatArrayOf(0.88f, 0.22f, 0.50f),
      hairColor = floatArrayOf(0.10f, 0.08f, 0.12f),
      hasMustache = false,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.56f, 0.18f, 0.72f),
    )

  // Tactical desert olive ranger outfit
  val DESERT_RANGER =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.CAP_HAT,
      skinColor = floatArrayOf(0.85f, 0.60f, 0.44f),
      tunicColor = floatArrayOf(0.42f, 0.52f, 0.30f),
      vestColor = floatArrayOf(0.26f, 0.28f, 0.20f),
      pantsColor = floatArrayOf(0.48f, 0.42f, 0.30f),
      shoeColor = floatArrayOf(0.22f, 0.18f, 0.14f),
      hairColor = floatArrayOf(0.10f, 0.09f, 0.08f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.36f, 0.46f, 0.26f),
    )

  // Vice PD Police Officer (deep tactical navy uniform, badge vest, dark boots & police cap)
  val POLICE_OFFICER =
    CharacterAppearance(
      build = BodyBuild.ATHLETIC_TOON,
      hairStyle = HairStyle.CAP_HAT,
      skinColor = floatArrayOf(0.90f, 0.67f, 0.51f),
      tunicColor = floatArrayOf(0.10f, 0.26f, 0.56f),
      vestColor = floatArrayOf(0.94f, 0.78f, 0.20f),
      pantsColor = floatArrayOf(0.08f, 0.14f, 0.28f),
      shoeColor = floatArrayOf(0.08f, 0.08f, 0.11f),
      hairColor = floatArrayOf(0.08f, 0.15f, 0.34f),
      hasMustache = true,
      hasRoundGlasses = false,
      brassButtons = true,
      headgearColor = floatArrayOf(0.10f, 0.22f, 0.48f),
    )
}

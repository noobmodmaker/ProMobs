# Smart Zombies (Forge 1.20.1)

Needs JDK 17. Copy `gradlew`, `gradlew.bat` and the `gradle/` folder from the official Forge 1.20.1 MDK
(files.minecraftforge.net) into this folder, then:

    ./gradlew build        # jar ends up in build/libs/
    ./gradlew runClient    # test in a dev client

Settings: `config/smartzombies-common.toml` after the first launch.

Behaviour: shields (raise vs. arrows/close range, drop to counter-attack), bows (stop and shoot at 5-24 blocks),
weapon switching (bow <-> sword, axe vs. shielding targets), +25% speed, night: +15% speed, +24 detection range,
hordes pull in nearby zombies, door breaking, unhelmeted zombies avoid sunlight.

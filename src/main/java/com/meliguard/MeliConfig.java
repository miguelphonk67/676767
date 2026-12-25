package com.meliguard;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public class MeliConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue TIMEOUT_SECONDS;

    // --- guard anti-inyeccion ---
    public static final ForgeConfigSpec.BooleanValue GUARD_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> GUARD_ACTION;
    public static final ForgeConfigSpec.IntValue GUARD_INTERVAL_SECONDS;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_DISABLE_ATTACH;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> KEYWORDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ALLOWED_AGENTS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED_CHECKS;

    // --- whitelist de mods ---
    public static final ForgeConfigSpec.BooleanValue MODLIST_ENABLED;
    public static final ForgeConfigSpec.BooleanValue MODLIST_EXEMPT_OPS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODLIST_ADMINS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODLIST;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("general");
        TIMEOUT_SECONDS = b.comment("Segundos que tiene el cliente para responder a una verificacion antes de ser expulsado")
                .defineInRange("timeoutSeconds", 15, 5, 120);
        b.pop();

        b.push("guard");
        GUARD_ENABLED = b.comment("Vigila el cliente mientras juega (agentes Java, attach en caliente, cambios en la carpeta mods)")
                .define("enabled", true);
        GUARD_ACTION = b.comment("Que hace el cliente al detectar algo: KICK = solo expulsa el server, BLOCK = expulsa y no deja volver a entrar hasta reiniciar el juego, CRASH = cierra el juego con un crash")
                .defineInList("action", "BLOCK", List.of("KICK", "BLOCK", "CRASH"));
        GUARD_INTERVAL_SECONDS = b.comment("Cada cuantos segundos (aprox., con variacion aleatoria) revisa el cliente y avisa al server")
                .defineInRange("intervalSeconds", 30, 5, 300);
        REQUIRE_DISABLE_ATTACH = b.comment("Exige que el juego se abra con el argumento de Java -XX:+DisableAttachMechanism. Con el, un injectable .jar no puede engancharse a la JVM en caliente. Cada jugador debe anadirlo en los argumentos de Java de su launcher")
                .define("requireDisableAttach", false);
        KEYWORDS = b.comment("Palabras (en minusculas) que, si aparecen en nombres de hilos o de clases en ejecucion, causan expulsion")
                .defineList("blockedKeywords", List.of("doomsday"), o -> o instanceof String);
        ALLOWED_AGENTS = b.comment("Fragmentos de argumentos JVM de agentes permitidos (en minusculas), por ejemplo la carpeta de un launcher legitimo")
                .defineList("allowedAgents", List.of(), o -> o instanceof String);
        IGNORED_CHECKS = b.comment("Comprobaciones a desactivar si dan falsos positivos: jvm-arg, attach, hilo, pila, mods")
                .defineList("ignoredChecks", List.of(), o -> o instanceof String);
        b.pop();

        b.push("modlist");
        MODLIST_ENABLED = b.comment("Solo entran jugadores cuyos mods coincidan EXACTAMENTE con la lista (ni uno mas, ni uno menos)")
                .define("enabled", false);
        MODLIST_EXEMPT_OPS = b.comment("Los operadores (nivel 2+) no pasan por la comprobacion. Si 'admins' tiene nombres, solo esos admins se la saltan")
                .define("exemptOps", true);
        MODLIST_ADMINS = b.comment("Quienes pueden cambiar la lista de mods (nick o UUID). Vacia = cualquier OP nivel 4. Con nombres = solo ellos (ademas de nivel 4)")
                .defineList("admins", List.of(), o -> o instanceof String);
        MODLIST = b.comment("Lista permitida, formato nombre.jar|sha256. Se genera con /meliguard whitelist capture <jugador>")
                .defineList("allowed", List.of(), o -> o instanceof String);
        b.pop();

        SPEC = b.build();
    }
}

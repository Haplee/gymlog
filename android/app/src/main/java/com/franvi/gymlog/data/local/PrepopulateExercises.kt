package com.franvi.gymlog.data.local

/**
 * Bundled public exercise reference catalog (isPublic = true).
 * Mirrors the standard GymLog public catalog with bilingual ES/EN names and metadata.
 */
object PrepopulateExercises {
    val publicCatalog: List<ExerciseEntity> = listOf(
        ExerciseEntity("pub_bench_barbell", "Press de banca con barra", "Barbell Bench Press", "chest", "pectoral mayor", "barbell", "horizontal_push", "external", true, "Retracción escapular, pies firmes y bajada controlada al pecho.", "Retract scapulae, plant feet firmly, lower bar under control to chest."),
        ExerciseEntity("pub_incline_db", "Press inclinado mancuernas", "Incline Dumbbell Press", "chest", "pectoral clavicular", "dumbbell", "incline_push", "external", true, "Banco a 30°, controla el estiramiento inferior y empuja sin bloquear codos.", "Set bench to 30°, control bottom stretch and press smoothly."),
        ExerciseEntity("pub_cable_fly", "Cruces en polea", "Cable Fly", "chest", "pectoral", "cable", "isolation", "external", true, "Mantén ligera flexión de codos y aprieta en el centro 1 segundo.", "Keep soft elbows and squeeze briefly at peak contraction."),
        ExerciseEntity("pub_dips", "Fondos en paralelas", "Parallel Bar Dips", "chest", "pectoral inferior / tríceps", "bodyweight", "vertical_push", "bodyweight_loaded", true, "Inclina el torso ligeramente hacia adelante para mayor énfasis en pecho.", "Lean torso slightly forward for chest bias; add load when ready."),
        ExerciseEntity("pub_pushup", "Flexiones", "Push-Up", "chest", "pectoral / core", "bodyweight", "horizontal_push", "bodyweight", true, "Cuerpo en línea recta desde talones hasta coronilla.", "Maintain a rigid plank line throughout every repetition."),

        ExerciseEntity("pub_deadlift", "Peso muerto convencional", "Conventional Deadlift", "back", "cadena posterior", "barbell", "hinge", "external", true, "Barra pegada a espinillas, espalda neutra y empuje desde el suelo.", "Keep bar close to shins, neutral spine, drive the floor away."),
        ExerciseEntity("pub_pullup", "Dominadas pronas", "Pull-Up", "back", "dorsal ancho", "bodyweight", "vertical_pull", "bodyweight_loaded", true, "Inicia deprimiendo escápulas y lleva el pecho hacia la barra.", "Initiate with scapular depression and drive chest toward the bar."),
        ExerciseEntity("pub_barbell_row", "Remo con barra", "Barbell Row", "back", "dorsal / romboides", "barbell", "horizontal_pull", "external", true, "Torso firme a ~45°, lleva la barra hacia el ombligo.", "Hinge torso firmly at ~45° and pull bar toward the lower ribs."),
        ExerciseEntity("pub_lat_pulldown", "Jalón al pecho", "Lat Pulldown", "back", "dorsal ancho", "cable", "vertical_pull", "external", true, "Tira con los codos hacia abajo evitando balanceo excesivo.", "Pull elbows down smoothly without excessive torso swing."),
        ExerciseEntity("pub_cable_row", "Remo sentado en polea", "Seated Cable Row", "back", "espalda media", "cable", "horizontal_pull", "external", true, "Extiende escápulas al frente y retrae con control al tirar.", "Allow controlled protraction and squeeze shoulder blades back."),
        ExerciseEntity("pub_db_row", "Remo con mancuerna unilateral", "Single-Arm Dumbbell Row", "back", "dorsal ancho", "dumbbell", "horizontal_pull", "external", false, "Apoya mano y rodilla, tira de la mancuerna hacia la cadera.", "Brace hand and knee, pull dumbbell smoothly toward the hip."),

        ExerciseEntity("pub_squat", "Sentadilla trasera", "Back Squat", "legs", "cuádriceps / glúteos", "barbell", "squat", "external", true, "Core bloqueado, rodillas siguen la punta de los pies y rompe el paralelo.", "Brace hard, track knees over toes, descend below parallel."),
        ExerciseEntity("pub_front_squat", "Sentadilla frontal", "Front Squat", "legs", "cuádriceps / core", "barbell", "squat", "external", true, "Codos altos para sostener la barra y torso lo más vertical posible.", "Keep elbows high and torso upright through the full squat."),
        ExerciseEntity("pub_rdl", "Peso muerto rumano", "Romanian Deadlift", "legs", "isquiosurales / glúteos", "barbell", "hinge", "external", true, "Bisagra de cadera hacia atrás manteniendo rodillas semirrígidas.", "Push hips straight back while keeping knees softly bent."),
        ExerciseEntity("pub_leg_press", "Prensa de piernas", "Leg Press", "legs", "cuádriceps", "machine", "squat", "external", true, "Baja profundo sin despegar el sacro del respaldo.", "Descend deep without lifting lower back off the pad."),
        ExerciseEntity("pub_leg_curl", "Curl femoral tumbado", "Lying Leg Curl", "legs", "isquiosurales", "machine", "isolation", "external", true, "Pega la cadera al banco y controla la fase excéntrica.", "Pin hips to the bench and control the lowering phase."),
        ExerciseEntity("pub_leg_ext", "Extensión de cuádriceps", "Leg Extension", "legs", "cuádriceps", "machine", "isolation", "external", true, "Pausa breve arriba y baja en 2 segundos.", "Pause briefly at top lockout and lower smoothly."),
        ExerciseEntity("pub_bulgarian", "Sentadilla búlgara", "Bulgarian Split Squat", "legs", "glúteo / cuádriceps", "dumbbell", "lunge", "external", false, "Equilibrio estable, desciende verticalmente con la pierna adelantada.", "Lower vertically over the front foot with stable hips."),
        ExerciseEntity("pub_calf_raise", "Elevación de gemelos", "Standing Calf Raise", "legs", "gemelos / sóleo", "machine", "isolation", "external", true, "Estiramiento completo abajo y pausa arriba.", "Full stretch at bottom and pause at peak flexion."),

        ExerciseEntity("pub_ohp", "Press militar con barra", "Overhead Press", "shoulders", "deltoides anterior", "barbell", "vertical_push", "external", true, "Aprieta glúteos y abdomen, empuja la barra en línea vertical.", "Squeeze glutes and core, press strictly overhead."),
        ExerciseEntity("pub_lat_raise", "Elevaciones laterales", "Lateral Raise", "shoulders", "deltoides lateral", "dumbbell", "isolation", "external", true, "Eleva ligeramente por delante del plano frontal sin encoger trapecio.", "Raise slightly in the scapular plane without shrugging."),
        ExerciseEntity("pub_face_pull", "Face pull en polea", "Face Pull", "shoulders", "deltoides posterior", "cable", "isolation", "external", true, "Tira hacia la frente con rotación externa de hombros.", "Pull rope toward forehead with external shoulder rotation."),
        ExerciseEntity("pub_arnold_press", "Press Arnold", "Arnold Press", "shoulders", "deltoides", "dumbbell", "vertical_push", "external", true, "Rota suavemente de agarre supino a prono durante el empuje.", "Rotate smoothly from palms-in to palms-out overhead."),

        ExerciseEntity("pub_barbell_curl", "Curl con barra", "Barbell Curl", "arms", "bíceps", "barbell", "isolation", "external", true, "Codos fijos al costado evitando impulso lumbar.", "Pin elbows by sides and avoid lower-back momentum."),
        ExerciseEntity("pub_hammer_curl", "Curl martillo", "Hammer Curl", "arms", "braquial / bíceps", "dumbbell", "isolation", "external", true, "Agarre neutro controlado durante todo el recorrido.", "Neutral grip with strict eccentric control."),
        ExerciseEntity("pub_tricep_pushdown", "Extensión tríceps polea", "Tricep Rope Pushdown", "arms", "tríceps", "cable", "isolation", "external", true, "Abre la cuerda al final y bloquea con control.", "Flare rope at bottom while keeping elbows fixed."),
        ExerciseEntity("pub_skull_crusher", "Press francés", "Skull Crusher", "arms", "tríceps", "barbell", "isolation", "external", true, "Flexiona codos llevando la barra detrás de la frente.", "Bend elbows smoothly behind the forehead for full stretch."),

        ExerciseEntity("pub_plank", "Plancha abdominal", "Front Plank", "core", "abdomen profundo", "bodyweight", "core", "bodyweight", true, "Retroversión pélvica y respiración diafragmática estable.", "Posterior pelvic tilt with steady controlled breathing."),
        ExerciseEntity("pub_hanging_raise", "Elevación de piernas colgado", "Hanging Leg Raise", "core", "recto abdominal", "bodyweight", "core", "bodyweight", true, "Eleva la pelvis hacia el pecho evitando balanceo.", "Curl pelvis upward without swinging momentum."),
        ExerciseEntity("pub_ab_wheel", "Rueda abdominal", "Ab Wheel Rollout", "core", "core / dorsal", "machine", "core", "bodyweight", true, "Extiende hasta donde mantengas columna neutra.", "Roll out only as far as lumbar remains neutral."),
        ExerciseEntity("pub_kb_swing", "Swing con kettlebell", "Kettlebell Swing", "full_body", "cadena posterior", "kettlebell", "hinge", "external", true, "Explosión de cadera, brazos actúan como ganchos.", "Explosive hip snap; arms remain relaxed hooks."),
        ExerciseEntity("pub_farmers_carry", "Paseo del granjero", "Farmer's Carry", "full_body", "agarre / trapecio / core", "kettlebell", "carry", "external", true, "Hombros atrás, pasos firmes y abdomen rígido.", "Shoulders packed, brisk steps, braced core.")
    )
}


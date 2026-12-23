package com.spark.habittracker

data class GymCatalogMovement(
    val nameRes: Int,
    val muscleRes: Int,
    val equipmentRes: Int,
    val equipmentKey: String
)

val GYM_MOVEMENT_CATALOG = listOf(
    GymCatalogMovement(R.string.gym_move_bench_press, R.string.gym_muscle_chest, R.string.gym_equipment_barbell, "BARBELL"),
    GymCatalogMovement(R.string.gym_move_incline_dumbbell_press, R.string.gym_muscle_upper_chest, R.string.gym_equipment_dumbbell, "DUMBBELL"),
    GymCatalogMovement(R.string.gym_move_cable_fly, R.string.gym_muscle_chest, R.string.gym_equipment_cable, "CABLE"),
    GymCatalogMovement(R.string.gym_move_push_up, R.string.gym_muscle_chest, R.string.gym_equipment_bodyweight, "BODYWEIGHT"),
    GymCatalogMovement(R.string.gym_move_lat_pulldown, R.string.gym_muscle_back, R.string.gym_equipment_cable, "CABLE"),
    GymCatalogMovement(R.string.gym_move_seated_row, R.string.gym_muscle_back, R.string.gym_equipment_cable, "CABLE"),
    GymCatalogMovement(R.string.gym_move_pull_up, R.string.gym_muscle_back, R.string.gym_equipment_bodyweight, "BODYWEIGHT"),
    GymCatalogMovement(R.string.gym_move_barbell_row, R.string.gym_muscle_back, R.string.gym_equipment_barbell, "BARBELL"),
    GymCatalogMovement(R.string.gym_move_squat, R.string.gym_muscle_quads, R.string.gym_equipment_barbell, "BARBELL"),
    GymCatalogMovement(R.string.gym_move_leg_press, R.string.gym_muscle_quads, R.string.gym_equipment_machine, "MACHINE"),
    GymCatalogMovement(R.string.gym_move_leg_extension, R.string.gym_muscle_quads, R.string.gym_equipment_machine, "MACHINE"),
    GymCatalogMovement(R.string.gym_move_lying_leg_curl, R.string.gym_muscle_hamstrings, R.string.gym_equipment_machine, "MACHINE"),
    GymCatalogMovement(R.string.gym_move_romanian_deadlift, R.string.gym_muscle_hamstrings, R.string.gym_equipment_barbell, "BARBELL"),
    GymCatalogMovement(R.string.gym_move_hip_thrust, R.string.gym_muscle_glutes, R.string.gym_equipment_barbell, "BARBELL"),
    GymCatalogMovement(R.string.gym_move_dumbbell_shoulder_press, R.string.gym_muscle_shoulders, R.string.gym_equipment_dumbbell, "DUMBBELL"),
    GymCatalogMovement(R.string.gym_move_lateral_raise, R.string.gym_muscle_shoulders, R.string.gym_equipment_dumbbell, "DUMBBELL"),
    GymCatalogMovement(R.string.gym_move_face_pull, R.string.gym_muscle_shoulders, R.string.gym_equipment_cable, "CABLE"),
    GymCatalogMovement(R.string.gym_move_dumbbell_curl, R.string.gym_muscle_biceps, R.string.gym_equipment_dumbbell, "DUMBBELL"),
    GymCatalogMovement(R.string.gym_move_triceps_pushdown, R.string.gym_muscle_triceps, R.string.gym_equipment_cable, "CABLE"),
    GymCatalogMovement(R.string.gym_move_calf_raise, R.string.gym_muscle_calves, R.string.gym_equipment_machine, "MACHINE"),
    GymCatalogMovement(R.string.gym_move_plank, R.string.gym_muscle_core, R.string.gym_equipment_bodyweight, "BODYWEIGHT")
)

fun filterGymMovements(
    movements: List<GymCatalogMovement>,
    equipmentFilter: String
): List<GymCatalogMovement> = if (equipmentFilter == "ALL") movements
else movements.filter { it.equipmentKey == equipmentFilter }

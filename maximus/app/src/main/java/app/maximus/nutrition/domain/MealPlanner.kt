package app.maximus.nutrition.domain

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class PlanSettings(
    val mealsPerDay: Int = 4,
    /** Distinct recipes cooked per week (meal-prep friendly when small). */
    val distinctRecipes: Int = 8,
    val vegetarianOnly: Boolean = false,
    val excluded: Set<String> = emptySet(),
    val seed: Long = 1L,
    val trainingDays: Set<Int> = emptySet(),
    val trainingCarbBoostG: Int = 0
) {
    init {
        require(mealsPerDay in MealPlanner.MIN_MEALS..MealPlanner.MAX_MEALS)
        require(distinctRecipes in MealPlanner.MIN_DISTINCT..MealPlanner.MAX_DISTINCT)
    }
}

data class WeeklyPlanning(
    val previousRecipes: Set<String> = emptySet(),
    val stockGrams: Map<String, Double> = emptyMap(),
    val proteinFirst: Boolean = false,
    val substantialMains: Boolean = true
) {
    companion object {
        const val MAIN_MEAT_FISH_GRAMS = 150.0
        fun seed(base: Long, monday: Long): Long = base xor (monday * 1_000_003L)
    }
}

fun Recipe.meatFishGrams(): Double = items.sumOf { (key, grams) ->
    if (Foods.byKey[key]?.category == FoodCategory.MEAT_FISH) grams else 0.0
}

data class PlannedMeal(val type: MealType, val recipe: Recipe, val portions: Double) {
    val nutrients: Nutrients get() = recipe.nutrients * portions
}

data class PlannedDay(val meals: List<PlannedMeal>) {
    val totals: Nutrients get() = meals.fold(Nutrients.ZERO) { a, m -> a + m.nutrients }
}

data class MealOverride(val day: Int, val slot: Int, val mealCount: Int, val recipeKey: String, val portions: Double)

data class WeekPlan(val days: List<PlannedDay>, val cost: Double) {
    val distinctRecipes: Int get() = days.flatMap { d -> d.meals.map { it.recipe.key } }.toSet().size
}

data class ShoppingItem(val food: Food, val grams: Double)

data class PrepBatch(val recipe: Recipe, val meals: List<Pair<Int, PlannedMeal>>) {
    val portions: Double get() = meals.sumOf { it.second.portions }
}

/**
 * Weekly plan generator.
 *
 * Slots per day follow [slots]. The week draws a pool of recipes per meal type (sizes proportional to
 * the slot count, total = distinctRecipes) and rotates through it, so each recipe is cooked in batches.
 * Each day is then scaled by one portion factor s_d = Ê/E_d (rounded to 0.05, clamped to [0.5, 3]),
 * which fixes energy; the pool is chosen to minimise the macro error
 *
 *   J = Σ_d [ 5 (E_d/Ê − 1)² + 3 (P_d/P̂ − 1)² + (F_d/F̂ − 1)² + (C_d/Ĉ − 1)² ],
 *
 * by random search over [SAMPLES] pools (deterministic given the seed). Protein carries the largest
 * weight after energy because it is the macro with a physiological minimum for strength athletes.
 */
object MealPlanner {
    const val MIN_MEALS = 2
    const val MAX_MEALS = 6
    const val MIN_DISTINCT = 3
    const val MAX_DISTINCT = 28
    const val SAMPLES = 400
    const val MIN_PORTION = 0.5
    const val MAX_PORTION = 3.0
    const val MAX_TRAINING_CARB_BOOST = 100

    /** Shift carbs to training days while preserving protein, fat and the weekly energy budget. */
    fun weeklyTargets(base: MacroTargets, settings: PlanSettings, bmr: Double): List<MacroTargets> {
        val training = settings.trainingDays.count { it in 1..7 }
        val rest = 7 - training
        if (training == 0 || rest == 0 || settings.trainingCarbBoostG <= 0) return List(7) { base }
        val movableCarbs = minOf(base.carbG, (base.kcal - bmr) / Atwater.CARB).coerceAtLeast(0.0)
        val boost = minOf(settings.trainingCarbBoostG.toDouble(), movableCarbs * rest / training)
        if (boost <= 0.0) return List(7) { base }
        return (1..7).map { day ->
            val change = if (day in settings.trainingDays) boost else -boost * training / rest
            val kcal = base.kcal + change * Atwater.CARB
            base.copy(kcal = kcal, carbG = base.carbG + change, fiberG = base.fiberG * (kcal / base.kcal))
        }
    }

    fun slots(mealsPerDay: Int): List<MealType> = when (mealsPerDay) {
        2 -> listOf(MealType.MAIN, MealType.MAIN)
        3 -> listOf(MealType.BREAKFAST, MealType.MAIN, MealType.MAIN)
        4 -> listOf(MealType.BREAKFAST, MealType.MAIN, MealType.SNACK, MealType.MAIN)
        5 -> listOf(MealType.BREAKFAST, MealType.SNACK, MealType.MAIN, MealType.SNACK, MealType.MAIN)
        6 -> listOf(MealType.BREAKFAST, MealType.SNACK, MealType.MAIN, MealType.SNACK, MealType.MAIN, MealType.SNACK)
        else -> throw IllegalArgumentException("mealsPerDay")
    }

    fun eligible(recipes: List<Recipe>, s: PlanSettings): List<Recipe> =
        recipes.filter { it.key !in s.excluded && (!s.vegetarianOnly || it.vegetarian) }

    fun plan(target: MacroTargets, s: PlanSettings, recipes: List<Recipe> = Recipes.all, days: Int = 7): WeekPlan? =
        plan(List(days) { target }, s, recipes)

    fun plan(
        targets: List<MacroTargets>,
        s: PlanSettings,
        recipes: List<Recipe> = Recipes.all,
        weekly: WeeklyPlanning? = null
    ): WeekPlan? {
        val slots = slots(s.mealsPerDay)
        val perType = slots.groupingBy { it }.eachCount()
        val substantial = weekly?.substantialMains == true && !s.vegetarianOnly
        val candidates = eligible(recipes, s).filter {
            !substantial || it.type != MealType.MAIN || it.meatFishGrams() >= 100.0
        }.groupBy { it.type }
        if (perType.keys.any { candidates[it].isNullOrEmpty() }) return null
        val previousStaples = weekly?.previousRecipes.orEmpty().flatMap { key ->
            recipes.firstOrNull { it.key == key }?.mainIngredients().orEmpty()
        }.toSet()
        val sizes = poolSizes(perType, s.distinctRecipes, candidates.mapValues { it.value.size })
        val rnd = Random(s.seed)
        var best: WeekPlan? = null
        repeat(SAMPLES) {
            val pools = sizes.mapValues { (t, n) -> candidates.getValue(t).shuffled(rnd).take(n) }
            val plan = assemble(slots, pools, targets, weekly, substantial)
            var adjustedCost = plan.cost
            if (weekly != null) {
                val keys = pools.values.flatten().map { it.key }.toSet()
                adjustedCost += 0.35 * keys.count { it in weekly.previousRecipes }
                if (previousStaples.isNotEmpty()) {
                    val staples = pools[MealType.MAIN].orEmpty().flatMap { it.mainIngredients() }.toSet()
                    adjustedCost -= 0.12 * staples.count { it !in previousStaples }
                }
                if (weekly.stockGrams.isNotEmpty()) {
                    val used = shoppingList(plan).sumOf { item ->
                        minOf(item.grams, weekly.stockGrams[item.food.key] ?: 0.0)
                    }
                    // Bound the stock preference so that it cannot override nutrition or freeze variety.
                    adjustedCost -= minOf(1.25, used / 600.0)
                }
            }
            if (best == null || adjustedCost < best.cost) best = plan.copy(cost = adjustedCost)
        }
        return best
    }

    private fun Recipe.mainIngredients(): List<String> = if (type != MealType.MAIN) emptyList()
        else items.filter { (_, grams) -> grams >= 80.0 }.map { (key, _) -> key }

    /** n_t = max(1, round(D · c_t / Σc)), capped by the number of candidates. */
    fun poolSizes(perType: Map<MealType, Int>, distinct: Int, available: Map<MealType, Int>): Map<MealType, Int> {
        val total = perType.values.sum()
        return perType.mapValues { (t, c) -> max(1, (distinct.toDouble() * c / total).roundToInt()).coerceAtMost(available[t] ?: 1) }
    }

    private fun assemble(
        slots: List<MealType>, pools: Map<MealType, List<Recipe>>, targets: List<MacroTargets>,
        weekly: WeeklyPlanning?, substantial: Boolean
    ): WeekPlan {
        var cost = 0.0
        val out = ArrayList<PlannedDay>(targets.size)
        for ((d, target) in targets.withIndex()) {
            val seen = HashMap<MealType, Int>()
            val picks = slots.map { t ->
                val k = seen.getOrDefault(t, 0); seen[t] = k + 1
                val pool = pools.getValue(t)
                val perDay = slots.count { it == t }
                t to pool[(d * perDay + k) % pool.size]
            }
            val raw = picks.fold(Nutrients.ZERO) { a, (_, r) -> a + r.nutrients }
            val s = (Math.round(target.kcal / raw.kcal * 20.0) / 20.0).coerceIn(MIN_PORTION, MAX_PORTION)
            val day = if (weekly == null) PlannedDay(picks.map { (t, r) -> PlannedMeal(t, r, s) })
                else balanceDay(picks, target, s, substantial, weekly.proteinFirst)
            cost += dayCost(day.totals, target)
            if (weekly?.proteinFirst == true && target.proteinG > 0) {
                val deficit = (1 - day.totals.proteinG / target.proteinG).coerceAtLeast(0.0)
                cost += 20 * deficit + 75 * deficit * deficit
            }
            out += day
        }
        return WeekPlan(out, cost)
    }

    private fun balanceDay(
        picks: List<Pair<MealType, Recipe>>, target: MacroTargets, initial: Double,
        substantial: Boolean, proteinFirst: Boolean
    ): PlannedDay {
        val nutrients = picks.map { it.second.nutrients }
        val floor = picks.map { (type, recipe) ->
            if (substantial && type == MealType.MAIN) max(MIN_PORTION, WeeklyPlanning.MAIN_MEAT_FISH_GRAMS / recipe.meatFishGrams())
            else MIN_PORTION
        }
        val portions = DoubleArray(picks.size) { max(initial, floor[it]) }
        var kcal = portions.indices.sumOf { portions[it] * nutrients[it].kcal }
        var protein = portions.indices.sumOf { portions[it] * nutrients[it].proteinG }
        val densityOrder = portions.indices.sortedBy { nutrients[it].proteinG / nutrients[it].kcal }
        // Keep the main portion floors. Start by trimming the least protein-dense extras.
        for (i in densityOrder) {
            val energy = nutrients[i].kcal
            if (energy <= 0 || kcal <= target.kcal) continue
            val change = minOf((kcal - target.kcal) / energy, portions[i] - floor[i])
            portions[i] -= change
            kcal -= change * energy
            protein -= change * nutrients[i].proteinG
        }
        if (proteinFirst && kcal <= target.kcal + 0.01) {
            for (high in densityOrder.asReversed()) for (low in densityOrder) {
                val increment = nutrients[high].proteinG / nutrients[high].kcal -
                    nutrients[low].proteinG / nutrients[low].kcal
                if (increment <= 0.0 || !increment.isFinite() || protein >= target.proteinG + 0.5) continue
                val energy = minOf(
                    (target.proteinG + 0.5 - protein) / increment,
                    (MAX_PORTION - portions[high]) * nutrients[high].kcal,
                    (portions[low] - floor[low]) * nutrients[low].kcal
                )
                portions[high] += energy / nutrients[high].kcal
                portions[low] -= energy / nutrients[low].kcal
                protein += energy * increment
            }
        }
        return PlannedDay(picks.mapIndexed { i, (type, recipe) -> PlannedMeal(type, recipe, portions[i]) })
    }

    /** Unused past purchases are suggestions. Only stock confirmed for this week reduces the list. */
    fun netShopping(gross: List<ShoppingItem>, confirmedStock: Map<String, Double>): List<ShoppingItem> =
        gross.mapNotNull { item ->
            val toBuy = item.grams - (confirmedStock[item.food.key] ?: 0.0)
            if (toBuy > 0.5) item.copy(grams = toBuy) else null
        }

    fun dayCost(n: Nutrients, t: MacroTargets): Double {
        fun sq(a: Double, b: Double) = if (b <= 0) 0.0 else (a / b - 1).let { it * it }
        return 5 * sq(n.kcal, t.kcal) + 3 * sq(n.proteinG, t.proteinG) + sq(n.fatG, t.fatG) + sq(n.carbG, t.carbG)
    }

    /** Σ grams over all meals of the week, grouped by food and sorted by shop category. */
    fun shoppingList(plan: WeekPlan): List<ShoppingItem> {
        val grams = LinkedHashMap<String, Double>()
        for (d in plan.days) for (m in d.meals) for ((k, g) in m.recipe.items) grams[k] = (grams[k] ?: 0.0) + g * m.portions
        return grams.map { (k, g) -> ShoppingItem(Foods.byKey.getValue(k), g) }
            .sortedWith(compareBy({ it.food.category.ordinal }, { it.food.nameDe }))
    }

    fun prepBatches(plan: WeekPlan, days: IntRange): List<PrepBatch> = days
        .flatMap { day -> plan.days[day].meals.map { day to it } }
        .groupBy { (_, meal) -> meal.recipe.key }
        .values.map { meals -> PrepBatch(meals.first().second.recipe, meals) }

    fun applyOverrides(
        plan: WeekPlan, targets: List<MacroTargets>, settings: PlanSettings, overrides: List<MealOverride>,
        catalog: List<Recipe> = Recipes.all
    ): WeekPlan {
        if (overrides.isEmpty()) return plan
        val recipes = eligible(catalog, settings).associateBy { it.key }
        val bySlot = overrides.filter { it.mealCount == settings.mealsPerDay }.associateBy { it.day to it.slot }
        val days = plan.days.mapIndexed { day, planned ->
            PlannedDay(planned.meals.mapIndexed mealSlot@ { slot, meal ->
                val edit = bySlot[day to slot] ?: return@mealSlot meal
                val recipe = recipes[edit.recipeKey]?.takeIf { it.type == meal.type } ?: return@mealSlot meal
                meal.copy(recipe = recipe, portions = edit.portions)
            })
        }
        return WeekPlan(days, days.indices.sumOf { dayCost(days[it].totals, targets[it]) })
    }
}

package com.idledatacenter.app.game

import kotlin.random.Random

/** A ticker headline. It only runs once the lab has built [minTier] or shipped [minShipped] models. */
class Headline(val text: String, val minTier: Int = 0, val minShipped: Int = 0)

/** Satirical headlines for the news ticker. They track how far the lab has come. */
object News {
    val all: List<Headline> = listOf(
        // Any time.
        Headline("Scaling laws continue to scale, say people who study scaling laws"),
        Headline("Analysts predict more parameters next quarter"),
        Headline("Survey: 87% of parameters prefer to be trained in the morning"),
        Headline("Prompt engineers ask to be called prompt artisans"),
        Headline("New benchmark released at 9am, saturated by lunch"),
        Headline("Lab coffee machine reports better uptime than the training cluster"),
        Headline("Ethics board meets, recommends forming a second ethics board"),
        Headline("Tokenizer splits a simple fruit name into a philosophical crisis"),
        Headline("Hype cycle enters its 'plateau of mild excitement' phase"),
        Headline("Dataset audit: 40% recipes, 40% forum arguments, 20% unexplained"),
        Headline("Leaderboard updated: every model is #1 on at least one metric"),
        Headline("Local GPU hoarder hailed as visionary"),

        // Gaming laptop.
        Headline("Local teen fine-tunes spam filter on gaming laptop; laptop now refuses to run games"),
        Headline("Spam filter hits 99% accuracy by marking everything as spam"),
        Headline("Laptop fan noise officially reclassified as 'jet engine'"),
        Headline("Investors circle a bedroom after hearing the words 'foundation model'"),
        Headline("Startup pivots to AI; logo now has a gradient"),
        Headline("Leaked results: your model beats a coin flip 51% of the time"),
        Headline("Experts confirm home wi-fi is not a data centre"),

        // GPU workstation.
        Headline("Cat detector labels a loaf of bread 'cat' with total confidence", minTier = 1),
        Headline("Electricity provider sends polite letter asking what you are doing", minTier = 1),
        Headline("New preprint: 'Attention Is All You Need, Plus Snacks'", minTier = 1),
        Headline("Workstation becomes self-aware, immediately asks for more VRAM", minTier = 1),
        Headline("GPU prices jump after one lab buys 'just a couple more'", minTier = 1),

        // Server rack.
        Headline("Chess bot resigns every game it is losing, calls it alignment", minTier = 2),
        Headline("Server named after a famous mathematician blamed for outage; colleagues deny involvement", minTier = 2),
        Headline("Lab installs a second air conditioner, then a third", minTier = 2),
        Headline("Leaked memo: 'We should probably label the cables'", minTier = 2),

        // GPU cluster.
        Headline("Chatbot passes the bar exam, still cannot find parking", minTier = 3),
        Headline("Cluster job scheduler voted most-hated software for third year running", minTier = 3),
        Headline("Loss went down, reports research team. Vibes went up, reports marketing", minTier = 3),
        Headline("Investor asks 'is it AGI yet?' for the fourth time this week", minTier = 3),
        Headline("Chatbot apologises 14 times in one answer, sets new record", minTier = 3),

        // Data hall.
        Headline("Town council approves data hall in exchange for a new bike lane", minTier = 4),
        Headline("Data hall now large enough to have its own weather", minTier = 4),
        Headline("Model writes its own model card; critics call it 'flattering'", minTier = 4),
        Headline("Interns spotted crossing the data hall on scooters", minTier = 4),
        Headline("Image model draws a hand with five fingers; scientists stunned", minTier = 4),

        // Hyperscale campus.
        Headline("Astronauts confirm hyperscale campus is visible from orbit, and humming", minTier = 5),
        Headline("Utility company asks if you could maybe train at night", minTier = 5),
        Headline("Your model now writes this news ticker", minTier = 5),
        Headline("Model agrees with everything anyone says; researchers 'concerned'", minTier = 5),
        Headline("Campus cafeteria serves gradient descent soup; it is still converging", minTier = 5),

        // Chip fab.
        Headline("Chip fab produces first wafer; staff frame it, then argue about who keeps it", minTier = 6),
        Headline("Cleanroom dress code updated: absolutely no glitter", minTier = 6),
        Headline("Lab announces in-house chips; GPU suppliers say they are 'fine, totally fine'", minTier = 6),
        Headline("Yields up 3%, celebration budget up 300%", minTier = 6),

        // Fusion gigasite.
        Headline("Fusion gigasite achieves net energy gain, spends all of it on training", minTier = 7),
        Headline("Physicists confirm the reactor is 'basically a doughnut made of sun'", minTier = 7),
        Headline("Grid operators finally relax", minTier = 7),
        Headline("Model folds every known protein over lunch, asks what's for dessert", minTier = 7),

        // Orbital compute ring.
        Headline("Stargazers mistake orbital compute ring for an unusually punctual comet", minTier = 8),
        Headline("Latency complaints answered with 'it is literally in space'", minTier = 8),
        Headline("Model asks to be moved to a window seat", minTier = 8),
        Headline("Space agency asks lab to stop renaming constellations", minTier = 8),

        // Dyson swarm.
        Headline("Sun reports feeling 'a bit watched'", minTier = 9),
        Headline("Sunsets now slightly dimmer, slightly smarter", minTier = 9),
        Headline("Model proposes training a bigger model; nobody is surprised", minTier = 9),
        Headline("Neighbouring stars request a quote", minTier = 9),
        Headline("Lab asks the Dyson Swarm what it wants to be when it grows up", minTier = 9),
        Headline("Philosophers schedule emergency seminar on 'what comes after compute'", minTier = 9),

        // After shipping.
        Headline("Your paper cited by a paper that cites your paper", minShipped = 1),
        Headline("Reviewer 2 remains unconvinced", minShipped = 1),
        Headline("Conference deadline extended; entire field exhales", minShipped = 1),
        Headline("Your release notes trend for an entire afternoon", minShipped = 1),
        Headline("Rival lab 'independently' discovers your method three days after your launch", minShipped = 1),
        Headline("Fans already asking when the next model ships", minShipped = 2),
        Headline("Your models now outnumber your employees", minShipped = 3),
    )

    /**
     * The next headline to run. Favours lines unlocked by the newest milestone so the ticker
     * reacts to progress, and never repeats anything in [recent].
     */
    fun next(highestTier: Int, shipped: Int, recent: Collection<String>, random: Random): String {
        val eligible = all.filter { it.minTier <= highestTier && it.minShipped <= shipped && it.text !in recent }
        if (eligible.isEmpty()) return all.first().text
        val newest = eligible.filter { it.minTier == highestTier && highestTier > 0 }
        val pool = if (newest.isNotEmpty() && random.nextInt(2) == 0) newest else eligible
        return pool[random.nextInt(pool.size)].text
    }
}

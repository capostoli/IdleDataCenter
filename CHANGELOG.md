# Changelog

Improvements are numbered in the order they were made. Each round was played on an Android
emulator before it was committed.

## Round 1: bugs, clarity and pacing

1. **Balance simulator.** `BalanceTest` plays the game with a model of an engaged player (who takes
   a moment to re-tap each bar) and prints a pacing timeline, so balance changes are measured
   rather than guessed.
2. **Prestige curve.** Citations now grow with the cube root of lifetime parameters instead of the
   square root of a much larger number (later made a fourth root; see 25). Shipping first becomes worth doubling your output after
   about 30 minutes instead of about 2 hours, and later runs stay 15 to 30 minutes long instead of
   collapsing to a few minutes each.
3. **"Build" in ×10 or ×100 mode** silently bought 10 or 100 units. The button now says
   "Build ×10".
4. **Income readout** counted only automated compute, so it read "+0 / sec" for the whole opening.
   It now includes runs you are tapping, and says "Tap your compute to start training" when idle.
5. **Clock-rollback exploit.** Turning the device clock back and then forward could pay the same
   offline hours twice. The last-seen time no longer moves backward.
6. **Milestone feedback.** Crossing an ownership milestone now shows a banner and plays a sound,
   and the label reads "speed ×2 at 50" instead of the ambiguous "next ×2 at 50".
7. **Lab-wide bonus made visible.** Owning 25 of every kind of compute doubles all output, but
   nothing in the game said so. A card now tracks progress toward it.
8. **When to ship.** The Release tab shows how much larger output would be after shipping and
   advises waiting until it at least doubles. The tab's badge now lights up at that point rather
   than at the first citation.
9. **Backup save.** Every save keeps the previous one, and loading falls back to it if the main
   save is unreadable.
10. **No more layout jumps.** The buy-amount selector used to appear above the list, pushing every
    card down under your finger. It is now a single "BUY ×1" chip in the header that cycles
    ×1 → ×10 → ×100 → MAX, shown on the Lab once you own 10 of something.
11. **Opening hint.** The paragraph of instructions (which also shifted the layout when it went
    away) is replaced by a bouncing "👆 Tap!" under the first laptop.

## Round 2: feel

12. **Floating payouts.** Every finished run sends a "+1.2K" drifting up from its bar. Automated
    compute that pays out many times a second is bundled into one label a second so it stays
    readable.
13. **Purchase pop.** The owned count springs when it goes up; buttons squish slightly while held
    and have a soft gradient instead of flat fills.
14. **Milestone sparks.** Crossing 25, 50, 100... throws a ring of sparks off that compute's icon,
    alongside the banner and sound.
15. **Rolling counter.** Big jumps in the parameter total (a grant, a viral moment) roll up over
    half a second instead of snapping.
16. **Haptic accents.** Milestones, achievements and shipping get a firmer buzz than a button tap
    (respects the haptics setting).
17. **Typeface.** Space Grotesk (SIL Open Font License) replaces the system font. It has true
    tabular figures, so numbers no longer jitter as they tick, and it gives the game a technical,
    lab-like voice. Credited in More → Settings and the README.
18. **One banner per burst.** Unlocking several achievements at once shows one banner listing them
    instead of queueing six that covered the Ship button for half a minute.

## Round 3: goals, news and story

19. **Goals.** Three short objectives sit at the top of the Lab, each with a reward worth some
    seconds of the lab's full output. A new lab starts with three that teach the basics (own 10
    laptops, build a workstation, hire your first team member); after that they are drawn from
    what you can do next: build the next tier, reach a speed milestone, hire, research, collect,
    tap, catch a viral moment. A claimed goal is replaced in the same slot, measured from after
    its reward, so it never arrives already done. The simulator claims goals too: the first
    worthwhile ship moves from about 30 to about 23 minutes.
20. **News ticker.** 70 satirical headlines about running an AI lab scroll under the income line.
    New ones unlock as the lab grows and after you ship, and the ticker favours lines about the
    hardware you just built.
21. **Story beats.** The first time you build each kind of compute, a short line of story plays.
22. **One-time tips.** Bulk buying, hiring, research and shipping each get a single pointer the
    first moment they matter, naming the tab to open.
23. **Achievement progress.** Locked achievements show a progress bar (log scale for parameter
    totals). Two new achievements for completing goals.
24. **Banners that fit.** Tips and story lines stay up longer and wrap to three lines.

## Round 4: perks

25. **Lab perks.** Citations can now be spent on seven permanent perks in the Release tab: Peer
    Review (all output ×2 per level, ten levels), Head Start (begin each lab with 10 laptops, then
    workstations, then racks), Alumni Network (cheaper team), Grant Writer (bigger goal rewards),
    Press Office (more frequent, longer viral moments), Night Shift (up to 48 hours of offline
    progress) and Retention Bonus (the team stays hired when you ship). Spending citations never
    lowers their +2% output bonus, so a perk is always a gain.
26. **Rebalanced for perks.** With perks, the simulator showed later labs collapsing to 3 minutes
    and goal rewards snowballing. Goals now pay on what the lab really earns, Grant Writer is
    gentler, and citations follow a fourth root (doubling them takes 16× the parameters, not 8×).
    Simulated labs now take about 27, 36, 17, 14 and 8 minutes to reach a ×2 ship.
27. **Early-ship warning.** Shipping before it would double your output now says so in the
    confirmation, in plain numbers.
28. **Tips stay out of the way.** A tip that points at a tab is not shown while you are already
    on it (the "time to ship" tip used to cover the Ship button). The header's income row has a
    fixed height, so the citation pill appearing after your first ship no longer nudges the
    screen.

## Round 5: reasons to come back

29. **Daily compute grant.** A seven-step ladder: each consecutive day pays more (5 to 60
    minutes of your lab's pace) and day 7 adds a Hype Cycle. Missing a day starts the ladder
    again. It waits until you have found your feet (1K parameters) so it never interrupts the
    first minute.
30. **A more useful welcome back.** The away screen lists your three biggest earners, says when
    you hit the unattended limit and which perk lifts it, and if you left with no team it tells
    you why nothing was trained instead of staying silent.
31. **Rarer viral moments.** One in five viral moments is now a Talent Poach (a free team member
    for your cheapest unmanaged compute) or a Breakthrough (the cheapest open research, free).
32. **Back up your lab.** Settings can copy your save to the clipboard as one line of text and
    paste one back, with a confirmation before anything is replaced.

## Round 6: 3D art

33. **Rendered icons instead of emoji.** All ten kinds of compute, plus citations, research,
    viral moments and trophies, are now stylised 3D models rendered in Blender with one shared
    camera, light rig and palette (`art/build_icons.py` rebuilds the whole set in about ten
    seconds). They show on the run buttons, research rows, goals, the citation card,
    achievements, story banners and the viral-moment bubble. Locked items show a greyed copy.
    The 14 pictures add 190 KB to the app as WebP.
34. **Viral bubble restyled** to a dark violet disc so the gold star reads against it.

## Round 7: an ending, and a reason to start again

35. **The Superintelligence project.** Owning a Dyson Swarm reveals a final project on the Lab
    tab. Finishing it (1 septillion parameters) shows an ending with your story so far.
36. **Paradigm Shift, a second prestige layer.** After the ending you can start over from a
    single laptop, losing citations and perks, for insights: each one makes every later ship
    earn 5% more citations, forever. Simulated: about 7 hours of active play to the first
    ending, under 3 for the second.
37. **Eras.** The header names your lab's era (Garage, Startup, Hyperscaler, Megaproject,
    Stellar) from the biggest compute you own, so each run has a visible arc.
38. **Fixed: a precision bug waiting for the second paradigm.** Citations were going to be
    counted as lifetime minus a starting point; at 1e25 lifetime parameters a new paradigm's
    early earnings vanish in that subtraction. Each paradigm now keeps its own count.
39. Two achievements (37 in total), two late-game headlines, and the Release tab shows this
    paradigm's parameters and your insights.

## Round 8: final pass

40. **Purchases are saved within a second.** Hires, research and compute were only saved by
    the 15-second autosave or when the app was paused, so the system killing the app could
    undo the last few purchases. Found by reinstalling mid-test; checked by force-stopping two
    seconds after hiring.
41. **Team rows use the 3D art** of the compute each person runs, matching Research.
42. New README screenshots, and the README describes perks, the daily grant, the ending and
    paradigms.

### Where it stands

77 unit tests pass, including a simulated player that reaches the ending in about 7 hours of
active play (first ship that doubles output at 27 minutes) and a second paradigm in under 3.
Known and left alone: very quick ship chains in the middle of the first paradigm (runs of 2 to 4
minutes around the 1h45m mark), and the viral-moment bubble can sit over the bottom-right of a
short list.

## Round 9: fixes and quality of life

43. **Fixed: a tapping goal could get stuck.** "Start 30 runs by hand" stayed on offer after the
    whole team was hired, when there was nothing left to tap, until the next ship. Goals that can
    no longer be finished are now swapped for new ones, and are never offered in the first place.
44. **Fixed: the daily grant could open on top of another dialog** (the ending, the paradigm
    confirmation, the welcome-back report). It now waits its turn.
45. **Fixed: the About line always said 1.0.0.** It now reads the installed version (1.1.0).
46. **Back goes to the Lab** from any other tab instead of closing the game.
47. **Time to afford.** Buttons you cannot afford yet say how long until you can ("in 45s") at the
    lab's current income. Research and team rows keep a line under the price for it, so rows never
    change height.
48. **Buy all, Hire all.** Research and Team have a button that buys every affordable piece of
    research, or hires every affordable team member, cheapest first. It is always laid out and
    greys out when there is nothing to buy, so it never pushes the list down. Research for compute
    you have not built can no longer be bought by any route.
49. **Hold to buy.** Holding a Buy button keeps buying, faster and faster, until you let go or run
    out of parameters.
50. **NEXT buy mode** buys exactly enough to reach the next speed milestone. The buy chip cycles
    ×1 → ×10 → ×100 → NEXT → MAX.
51. **Release tab facts:** how long this lab has run, the citation pace (citations per hour of this
    lab), and your quickest ship. The Ship button glows and breathes once shipping would double
    output.
52. **Where output comes from.** Stats shows each kind of compute's share of income with bars,
    and every lab-wide multiplier (citations, Peer Review, the lab-wide bonus, research,
    achievements, an active boost).

## Round 10: animations

53. **Parameters fly into the counter.** Claiming a goal, collecting a viral moment, the daily
    grant and the welcome-back report each send a spray of glowing parameters along a curve into
    the big counter, which swells as they land. One effects layer draws every particle on a single
    canvas, and it only runs while something is in flight.
54. **Rocket launch.** Shipping a model plays a three-second launch: a dark sky, smoke rolling off
    the pad, a flame attached to the nozzle, a long soft trail, and then the payoff (citations
    earned, how productive the next lab starts). Tap to skip.
55. **Paradigm warp.** Starting a new paradigm streaks the stars past, flashes, and names the new
    paradigm.
56. **Purchase sparkle.** Buying compute throws a small burst of sparks and a ring from the button.
57. **Tab transitions.** Tabs slide and fade a short way in the direction you moved.
58. **Welcome back, counted.** The welcome-back total counts up, with each kind of compute's share
    listed under its 3D art. The daily grant's seven-day ladder pops in step by step, and today's
    step glows.
59. **Banners arrive with their art popping in**, and achievement banners get a light sweep across
    them.
60. **Tab bar life.** Icons hop when picked, and a tab's "something new" dot sends out a ripple.
61. **Viral moments bob** and have three sparks circling them; collecting one bursts. Fixed: the
    "Viral moment!" label under the bubble did nothing when tapped. The bubble and its label are
    now one target.
62. **Reduce motion** in Settings turns off particles, the launch and warp scenes, tab slides,
    bobbing and pulsing. It starts switched on when the phone's own animations are off.
    Debug builds can preview the warp from Settings.

## Round 11: new 3D models

63. **Seven perk models** made in Blender with the same lighting and camera as the rest: a peer
    review page under a magnifier (Peer Review), a checkered start flag (Head Start), a graduation
    cap (Alumni Network), a grant application with a seal (Grant Writer), a megaphone (Press
    Office), a coffee mug under a crescent moon (Night Shift) and a wrapped gift (Retention).
64. **Boost models:** a flame for Hype, a lightning bolt for Overclock, and a stack of grant coins.
65. **A rocket** for shipping, used in the launch scene and the ship banner.
66. **A procurement robot**, ready for the perk in the next round.
67. **Perk rows** on the Release tab show their model, and unlocking or upgrading a perk now gets
    a banner with it ("Head Start I", and what it does).
68. **The boost pill** in the header shows a flame or a bolt, and the citations pill shows the
    citation scroll instead of an emoji.
69. **Every banner has art now:** viral moments by what they gave (grant coins, the hire's compute,
    the research bulb), speed milestones the bolt, a ship the rocket, the daily grant's hype day
    the flame.
70. **Goal icons:** hiring and owning goals show the compute they are about, earning goals the
    grant coins.
71. **The daily grant's seventh day** shows the hype flame instead of an emoji.
72. **Art pipeline:** `build_icons.py --webp DIR` writes the 256 px WebPs straight into the app's
    resources; the README lists all 26 models.

## Round 12: new features

73. **Rush.** Tapping the icon of compute your team already runs doubles its speed for a few
    seconds; each tap adds 1.5 s, up to 8 s. An amber ring drains around the icon and the card
    says RUSH ×2. It never applies while you are away. Tapping goals now read "Tap your compute
    30 times" and count rushes too, so they no longer go stale once the whole team is hired.
74. **Procurement perk** (60 and 250 citations). Level 1 hires each team member the moment you
    can afford them, with a banner saying who; level 2 also buys research the moment you can,
    quietly. A switch on the perk turns it off and on.
75. **Swap a goal.** Each unfinished goal has a swap button that trades it for a different goal,
    once every five minutes of play. The goal card shows the wait.
76. **Compute details.** Tapping a compute card's name opens a sheet: how long a run takes, what
    it pays, its share of income, its speed and output multipliers, research bought, who runs
    it, the next speed milestones, and the story line from when it was first built.
77. **Lab journal** (More → Journal): every new kind of compute with its story, each shipped
    model (citations, time in the lab, quickest yet), perks, the Superintelligence and paradigm
    shifts, dated. Older saves start it with what they already built, marked "Before the
    journal". The More tab's first section is now called Awards so four sections fit.
78. **Income chart** in Stats: the last ten minutes of income, a reading every five seconds.
79. **The ship dialog says what comes next:** how many citations you will have to spend, and
    which perks shipping puts within reach.
80. **Eleven new achievements:** Laptop Landfill (1,000 laptops), Scaling Hypothesis (1Sx
    parameters), Continuous Deployment (25 ships), Move Fast (ship within 10 minutes of a lab
    starting), Fully Vested (every perk), Trendsetter (50 viral moments), Overachiever (200
    goals), Creature of Habit (a seven-day daily streak), Sleep Is for Humans (a lab that
    trained 8 hours without you), Structure of Revolutions (the third paradigm) and
    Overprovisioned (200 of every kind of compute).
81. **Five new sounds,** made by `tools/gen_sfx.mjs` like the rest: a rocket lift-off with the
    launch scene, a rising warp for a new paradigm, a chime for perks, a light tick for each
    rush tap, and coins tinkling when parameters land in the counter. The first seven sounds
    are byte-for-byte unchanged.
82. **Era colours.** The header's glow shifts with the era: garage navy, startup teal,
    hyperscaler indigo, megaproject violet, stellar plum.

## Round 13: polish, accessibility and a bug review

83. **Rush can't pump rewards.** Goal rewards, the daily grant and Compute Grants are paid on the
    lab's pace, and a rush counted toward it: tapping every machine just before claiming paid
    about twice as much, and lifted Best income too. Payouts and the record now ignore rush;
    rushing still doubles what the machines themselves train. Found by a code review of
    Rounds 10 to 12; a test covers it.
84. **Journal kept updating when full.** The journal holds 300 entries. Once full, its length
    stopped changing, so the cached list never refreshed and new ships and perks did not show
    until the app restarted.
85. **One Back closes the details sheet.** The sheet could stop half open, and Back then only
    moved it up a notch. It now opens at full height and closes in one press.
86. **Smaller fixes from the review.** The income chart said "Last 10m" for 9m 55s of readings.
    The daily grant waits until a launch or warp scene has finished instead of popping over it.
    With animations switched off for the whole phone, shipping and paradigm shifts skip their
    long scenes and sounds, as they already did with the in-game Reduce motion. The tap-to-skip
    layer on those scenes no longer rebuilds every frame. A run about to finish reads "0.1s",
    never "0.0s".
87. **Milestone haptics on Android 8 to 10.** The milestone buzz used a vibration pattern that
    arrived in Android 11, so older phones felt nothing. They get a long-press buzz instead.
88. **TalkBack.** Section titles are headings. The parameter counter reads the real total, not a
    frame of its roll. Banners are announced as they arrive. A badged tab says "Something new".
    Each goal reads as one line. Achievements say "Unlocked" or "Locked, 40% of the way". Every
    switch row (settings and the Procurement switch) is a single target that reads its state,
    so the label can be tapped as well as the switch.
89. **Tablets.** The header, tabs and floating buttons stop at 640dp wide and sit centred,
    instead of stretching cards into long thin strips. The header's era glow still spans the
    screen.
90. **3D art on the big buttons.** Ship the model shows the rocket instead of an emoji, and
    citation prices on Ship and on every perk show the citation scroll, matching the rest of
    the game.
91. **Version 1.2.0** (versionCode 3). Lint tidy-ups: an unused colour removed, the save uses
    the KTX `edit {}` helper, and SectionTitle takes its modifier first like other composables.
92. **README.** Describes rush, Procurement, goal swaps, the journal, the details sheet, the
    NEXT buy mode, the scenes and their Reduce motion switch, 48 achievements and 26 models,
    with five new screenshots: the Lab mid-rush, the details sheet, perks, the launch and the
    journal.

### Where it stands

96 unit tests pass. The simulated player first ships at 27 minutes, trains the Superintelligence
after 6h 29m of active play and reaches a second one 2h 21m into the next paradigm. Still left alone:
the quick ship chains around the 1h45m mark, which feel rewarding rather than broken, and the
portrait lock, which Android 16 ignores on large screens (the layout now copes either way).

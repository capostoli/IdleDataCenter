# Changelog

Improvements are numbered in the order they were made. Each round was played on an Android
emulator before it was committed.

## Round 1: bugs, clarity and pacing

1. **Balance simulator.** `BalanceTest` plays the game with a model of an engaged player (who takes
   a moment to re-tap each bar) and prints a pacing timeline, so balance changes are measured
   rather than guessed.
2. **Prestige curve.** Citations now grow with the cube root of lifetime parameters instead of the
   square root of a much larger number. Shipping first becomes worth doubling your output after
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

# Where to post Sundial, and what to say

Drafts to paste and edit. **Nothing here has been posted.** Posting needs your own
accounts, and every forum below wants a person rather than an advert: read the sidebar,
and post from an account with comment history there, or the post is removed.

**Links to carry in every post**

- Google Play (USD 0.99): https://play.google.com/store/apps/details?id=com.roberrini.sundial
- Source, MIT, free APK: https://github.com/Jeremie-R/sundial-widget

**Be straight about the price.** A dollar is a symbolic price and reads as one — say so,
and say the same build is free on GitHub. Stated up front it is a story people like;
discovered in the comments it is what gets a dev buried.

---

## 1. Find the threads yourself

Reddit refuses the tools in this session, so these are queries to paste into Reddit's own
search — not threads anyone has verified.

```
sundial widget android
sun path widget android
sunrise sunset widget material you
daylight remaining widget android
24 hour clock widget android sunrise
```

Narrow with `subreddit:androidapps`, `subreddit:Android`. Sort by New as well as
Relevance — an old "does this exist?" thread still pulls Google traffic, and an answer on
it keeps earning for years.

**The Apple Watch angle: search the right names.** People asking for this on Android name
the *Solar* watch face or the iOS "Sunrise/Sunset" complication, not "sundial". Those two
terms pull threads that "sundial widget" misses entirely.

---

## 2. Where, and the angle for each

| Venue | Angle | Notes |
|---|---|---|
| r/androidapps | A Material You widget nobody else makes | Dev posts usually need a flair and a participation history. Check the sidebar. |
| r/Android | Only via the weekly app thread | A standalone promo post is removed. |
| r/MaterialDesign, r/Android_Design | The dial as a design object | Lead with the screenshot, not the link. |
| r/SideProject, r/IMadeThis | The making-of | Small audience, no promo rules to trip on. |
| r/AskPhotography, r/photography | Golden hour at a glance | Only as a comment on a real question. Never a standalone post. |
| XDA Forums → Apps & Games | The classic home for an indie widget | A long-lived thread you bump once per release. |
| Hacker News, Show HN | The astronomy and the RemoteViews constraints | Lands as an *engineering* story, not an app pitch. |
| Lemmy: !android@lemmy.world | Friendlier to devs than Reddit | Low volume, near-zero risk. |

### Two venues deliberately dropped

**IzzyOnDroid, r/fossdroid and the FOSS-Android crowd.** Their
[inclusion policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/) requires an
app be free *"as in 'free beer' and as in 'free speech'"*, and separately states: *"We are
strongly opposed to apps which are fully or in part created by generative AI tools…
Vibe-coded apps will be rejected."* This repo's public history carries `Co-Authored-By:
Claude` on every commit. A submission would be rejected, and the same sentiment runs
through those subreddits. Not worth the walk-in.

---

## 3. The posts

### r/androidapps — self post

> **Title:** [Dev] Sundial — the whole day as a 24-hour dial: sunrise, sunset, twilight and the moon, no internet permission
>
> I wanted a widget that answered "how much daylight is left?" without arithmetic, and
> everything I found was a weather app with a sun bolted on.
>
> Sundial is a 24-hour dial: midnight at the bottom, noon at the top. The arc is the time
> between sunrise and sunset, a thinner bar carries on to astronomical dawn and dusk, and
> a small sun moves along it through the day. The shape of it changes with the season and
> your latitude, which I did not expect to like as much as I do.
>
> - Material You — it takes its colours from your wallpaper, light and dark
> - 2×2 with a clock in the middle, or a 1×1 that is nothing but the sun path
> - A library of widgets, each with its own look, palette, face and city. Pin one to any
>   of 109 cities and it shows that city's day in that city's own time
> - Six clock faces, including one that writes the city's name where the date goes
> - Sun and moon computed on the device (NOAA and Meeus). **The app has no internet
>   permission at all**, so nothing can leave your phone even if I wanted it to. No
>   accounts, no ads, no analytics.
>
> It is a dollar on Play — a symbolic price, and what you are paying for is updates
> arriving on their own. The source is MIT and the same signed APK is free in the GitHub
> releases; I am not going to pretend otherwise in my own post.
>
> Play: https://play.google.com/store/apps/details?id=com.roberrini.sundial
> GitHub: https://github.com/Jeremie-R/sundial-widget
>
> Happy to answer anything about the astronomy, or about fighting RemoteViews, which is
> most of what building an Android widget actually is.

### A comment, for "does an app like this exist?" threads

Keep it this short. One link, disclosed, no pitch.

> I wrote one for exactly this — Sundial, a 24-hour dial with the sunrise-to-sunset arc
> and the twilight bands, Material You colours, no internet permission. It is a dollar on
> Play, and the same build is free on GitHub if you would rather:
> https://github.com/Jeremie-R/sundial-widget — my app, so take the plug as read.

### Show HN

> **Title:** Show HN: Sundial – an Android widget that draws the day as a 24-hour sun path
>
> The dial runs midnight to midnight with the daylight arc drawn where it actually falls,
> so the widget's shape changes with the season and the latitude.
>
> Two things were harder than they look. The astronomy is easy to get *almost* right: the
> full moon is the moment the moon is 180° from the sun in ecliptic longitude, not the
> moment it is most lit — the moon rides a few degrees off the ecliptic, so the lit
> fraction peaks near 0.9986 and a little away from opposition. And Android's RemoteViews
> cannot set a typeface, so every font the widget offers is either a pre-placed view
> toggled by visibility, or painted straight into a bitmap.
>
> MIT, no internet permission, runs entirely on the device. Free APK in the releases; it
> is also a dollar on Play if you want automatic updates.
>
> https://github.com/Jeremie-R/sundial-widget

### XDA — Apps & Games

The r/androidapps body, with the screenshots inline (XDA renders them in the thread).
Keep the thread for release notes, one reply per version.

---

## 4. What not to do

- Do not post the same text to several subreddits the same day. Reddit's spam filter
  catches it and the posts vanish silently.
- Do not answer an old thread with just a link. Say what the app does in one sentence, so
  the comment is useful to someone who never clicks.
- Do not argue in the comments about the dollar. State it once, in the post, and let it go.
- Do not post to a subreddit you have never commented in.

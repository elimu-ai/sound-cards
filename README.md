# Sound Cards 🎶

Android application for teaching and assessing phonemic awareness

Literacy skills:
* [`PHONEMIC_AWARENESS`](https://github.com/elimu-ai/wiki/blob/main/literacy-skills/PHONEMIC_AWARENESS.md)

<img width=480 src="https://cloud.githubusercontent.com/assets/15718174/26796195/da057c0c-4a28-11e7-807b-1325f200883a.png" />

See demo at https://www.youtube.com/watch?v=PQV8AvcU_3c

## Assessment Events

The student's first answer in each task is reported to the
[elimu.ai Analytics](https://github.com/elimu-ai/analytics) app as a literacy assessment event:

| Field | Value |
| --- | --- |
| `literacySkill` | `PHONEMIC_AWARENESS` |
| `masteryScore` | `1.0` if the correct card was pressed, otherwise `0.0` |
| `timeSpentMs` | Time from the task being opened until the answer |
| `additionalData` | `{"sound_id": 1, "word_ids_presented": [2, 3], "word_id_selected": [2]}` |

## Installation

> [!IMPORTANT]
> Note: This app depends on the [elimu.ai Content Provider](https://github.com/elimu-ai/content-provider) to be installed.
> To store assessment events, the [elimu.ai Analytics](https://github.com/elimu-ai/analytics) app
> must also be installed.

---

<p align="center">
  <img src="https://github.com/elimu-ai/webapp/blob/main/src/main/webapp/static/img/logo-text-256x78.png" />
</p>
<p align="center">
  elimu.ai - Free open-source learning software for out-of-school children 🚀✨
</p>
<p align="center">
  <a href="https://elimu.ai">Website 🌐</a>
  &nbsp;•&nbsp;
  <a href="https://github.com/elimu-ai/wiki#readme">Wiki 📃</a>
  &nbsp;•&nbsp;
  <a href="https://github.com/orgs/elimu-ai/projects?query=is%3Aopen">Projects 👩🏽‍💻</a>
  &nbsp;•&nbsp;
  <a href="https://github.com/elimu-ai/wiki/milestones">Milestones 🎯</a>
  &nbsp;•&nbsp;
  <a href="https://github.com/elimu-ai/wiki#open-source-community">Community 👋🏽</a>
  &nbsp;•&nbsp;
  <a href="https://www.drips.network/app/drip-lists/41305178594442616889778610143373288091511468151140966646158126636698">Support 💜</a>
</p>

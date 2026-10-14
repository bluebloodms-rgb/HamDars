# HamDars — PERSONAS.md (Phase 2 Product Gate)

> 2–3 concrete user personas demonstrating the overlap of Study, Work, and Personal life across the seven shared horizontal systems.

---

## Persona 1: Working Student (Maryam)

### Profile
- **Age:** 23
- **Status:** 4th-year Computer Engineering student + part-time frontend developer (20 hrs/week)
- **Device:** Samsung Galaxy A54 (Android 14), Persian locale, RTL
- **Pain Points:** Study tasks scattered across Google Calendar, Trello for work, habit tracker app, Notion for notes. No unified view of "what do I do today?"

### Domain Balance
| Domain | % Time | Key Activities |
|--------|--------|----------------|
| Study | 50% | Lectures, lab sessions, assignments, exam prep, vocab review |
| Work | 30% | Frontend tasks, code reviews, sprint planning, client meetings |
| Personal | 20% | Gym (3×/week), Persian literature reading, family time |

### Day-in-Life Workflow (Tuesday)

| Time | Domain | HamDars Interaction | Shared System Used |
|------|--------|---------------------|-------------------|
| 07:00 | Personal | Wake → Open HamDars → Daily Overview shows: 3 Work tasks, 2 Study tasks, 1 Habit check | **Daily Overview** |
| 07:30 | Personal | Tap habit ring → Mark "Morning stretch" (Chelleh day 12) | **Goals/Habits** (Chelleh) |
| 08:00 | Work | Commute → Review Work tasks in Tasks view (domain=WORK filter) | **Tasks** (domain=WORK) |
| 09:00 | Work | Meeting: "Sprint Planning" → Create Meeting Note in project "E-commerce Refactor" | **Notes** (linked to Project) |
| 09:45 | Work | Extract action items from Meeting Note → "Fix checkout bug" → becomes Work Task | **Tasks** (domain=WORK, contextId=projectId) |
| 12:00 | Study | Lunch break → Open Vocab deck → Review 15 cards (SM-2 queue) | **Vocab** (domain) |
| 13:30 | Study | Lecture: "Advanced Algorithms" → Quick-add via NL parser: "تمرین فصل ۳ دوشنبه ۱۴:۳۰" | **AI Organizer** (local NL parse) |
| 15:00 | Study | Lab session → Auto-planner places "Advanced Algo exercise" in evening gap | **Planning** (AutoPlanner) |
| 17:00 | Personal | Gym → Mark "Gym session" habit (Chelleh day 12) | **Goals/Habits** (Chelleh) |
| 19:00 | Study | Evening study block → "Advanced Algo exercise" (Auto-placed) → Complete | **Tasks** (domain=STUDY) |
| 20:30 | Personal | Persian literature → Create Private Note (encrypted) "Chapter 3 reflections" | **Notes** (isPrivate=true) |
| 22:00 | All | Daily Overview → Review completed: 5 Study, 3 Work, 2 Personal → AI daily briefing | **Daily Overview** + **AI Organizer** |

### Cross-Domain Pain Points Solved
| Before HamDars | With HamDars |
|----------------|--------------|
| Work task in Trello, study task in Google Calendar, habit in Loop | **One Tasks view** with domain filter |
| Meeting notes in Notion, action items lost in chat | **Meeting Note → Action Item → Work Task** (one tap) |
| Habit streak in Loop, study streak in Anki | **Unified Goals/Habits** (Chelleh engine) |
| No unified "today" view | **Daily Overview** aggregates all domains |

---

## Persona 2: Researcher/Intern (Arash)

### Profile
- **Age:** 26
- **Status:** PhD candidate (Computer Vision) + Research Assistant (20 hrs/week)
- **Device:** Pixel 7 (Android 14), Persian locale, RTL
- **Pain Points:** Research tasks in Obsidian, lab schedule in Google Calendar, paper reading in Zotero, experiment tracking in spreadsheet. No unified view of research + teaching + personal.

### Domain Balance
| Domain | % Time | Key Activities |
|--------|--------|----------------|
| Study (Research) | 55% | Paper reading, experiment design, coding, writing, thesis chapters |
| Work (TA/RA) | 30% | Lab sessions, grading, office hours, weekly seminars |
| Personal | 15% | Running (3×/week), meditation, Persian poetry |

### Day-in-Life Workflow (Wednesday)

| Time | Domain | HamDars Interaction | Shared System Used |
|------|--------|---------------------|-------------------|
| 06:30 | Personal | Run → Mark "Morning run" habit (Chelleh day 45) | **Goals/Habits** (Chelleh) |
| 08:00 | Work | Lab meeting → Meeting Note in project "CVPR 2026 Submission" | **Notes** (linked to Project) |
| 08:45 | Work | Extract action items → "Refactor data loader" → Work Task (projectId) | **Tasks** (domain=WORK) |
| 09:30 | Study | Paper reading session → "Read: Diffusion Models beat GANs" → Study Task (domain=STUDY) | **Tasks** (domain=STUDY) |
| 10:30 | Study | Experiment coding → Auto-planner places "Implement ablation study" in afternoon | **Planning** (AutoPlanner) |
| 12:00 | Personal | Lunch → Mark "Meditation 10min" habit | **Goals/Habits** (Chelleh) |
| 13:00 | Study | Deep work block → "Implement ablation study" → Complete | **Tasks** (domain=STUDY) |
| 15:00 | Work | Office hours → Create Meeting Note "Student Q&A" (no action items) | **Notes** (linked to Project) |
| 17:00 | Personal | Run → Mark "Evening run" habit | **Goals/Habits** (Chelleh) |
| 19:00 | Study | Thesis writing → Create Personal Note (encrypted) "Chapter 3 outline" | **Notes** (isPrivate=true) |
| 21:00 | All | Daily Overview → Review: 4 Study, 2 Work, 3 Personal (habits) → AI briefing | **Daily Overview** + **AI Organizer** |

### Cross-Domain Pain Points Solved
| Before HamDars | With HamDars |
|----------------|--------------|
| Research tasks in Obsidian, lab schedule in Calendar | **Unified Calendar** with domain filters |
| Experiment tracking in spreadsheet, tasks in Trello | **Unified Tasks** with domain=STUDY/WORK |
| Private research thoughts in plain text files | **Private Notes** (encrypted, biometric) |
| No unified "what did I accomplish today" | **Daily Overview** + **AI daily briefing** |

---

## Persona 3: Transitioning Graduate (Sara)

### Profile
- **Age:** 25
- **Status:** Recent CS graduate, actively job hunting + freelance projects + skill building
- **Device:** Xiaomi 13T (Android 14), Persian locale, RTL
- **Pain Points:** Job applications in Notion, freelance tasks in Todoist, learning in Coursera/Anki, personal finance in Excel. No unified view of "job hunt + freelance + learning + life."

### Domain Balance
| Domain | % Time | Key Activities |
|--------|--------|----------------|
| Work (Job Hunt + Freelance) | 50% | Applications, interviews, freelance coding projects, portfolio |
| Study (Skill Building) | 30% | System Design course, LeetCode, English vocab, system design |
| Personal | 20% | Yoga (3×/week), budgeting, family time |

### Day-in-Life Workflow (Thursday)

| Time | Domain | HamDars Interaction | Shared System Used |
|------|--------|---------------------|-------------------|
| 07:00 | Personal | Yoga → Mark "Morning yoga" habit (Chelleh day 8) | **Goals/Habits** (Chelleh) |
| 08:30 | Work | Job application → Create Work Task "Apply to Company X" (projectId=Job Hunt) | **Tasks** (domain=WORK) |
| 09:30 | Work | Interview prep → Meeting Note "Company X interview" → Action item "Review system design" | **Notes** (linked to Project "Job Hunt") |
| 11:00 | Study | System Design course → Study Task "Watch: Scaling webapps" (domain=STUDY) | **Tasks** (domain=STUDY) |
| 13:00 | Personal | Lunch → Mark "Lunch walk" habit | **Goals/Habits** (Chelleh) |
| 14:00 | Work | Freelance project → Work Task "API integration" (projectId=Freelance) | **Tasks** (domain=WORK) |
| 16:00 | Study | LeetCode session → "Solve: LRU Cache" → Study Task | **Tasks** (domain=STUDY) |
| 18:00 | Personal | Yoga → Mark "Evening yoga" habit | **Goals/Habits** (Chelleh) |
| 19:30 | Personal | Private Note (encrypted) "Salary negotiation notes for Company X" | **Notes** (isPrivate=true) |
| 20:30 | All | Daily Overview → Review: 3 Study, 4 Work, 3 Personal → AI briefing | **Daily Overview** + **AI Organizer** |
| 21:00 | Study | Vocab review → "Technical English" deck (SM-2) | **Vocab** (domain) |

### Cross-Domain Pain Points Solved
| Before HamDars | With HamDars |
|----------------|--------------|
| Job apps in Notion, freelance in Todoist | **Unified Tasks** (domain=WORK, projectId=Job Hunt/Freelance) |
| Interview prep notes in Google Docs | **Meeting Notes** linked to "Job Hunt" project |
| Learning progress in multiple apps | **Unified Tasks** (domain=STUDY) + Vocab deck |
| No view of "what's my total workload today" | **Daily Overview** + **AI daily briefing** |

---

## Cross-Persona Patterns

| Shared System | Persona 1 (Working Student) | Persona 2 (Researcher) | Persona 3 (Transitioning Grad) |
|---------------|----------------------------|------------------------|--------------------------------|
| **Tasks** | Study/Work/Personal domains | Study/Work domains | Study/Work domains |
| **Notes** | Meeting notes + Private notes | Meeting notes + Private research notes | Interview notes + Private negotiation notes |
| **Calendar** | Classes + Work shifts + Gym | Lab meetings + Running + Seminars | Interviews + Freelance + Yoga |
| **Goals/Habits** | Chelleh (gym) + Vocab | Chelleh (run/meditation) | Chelleh (yoga) |
| **Projects** | Course projects + Work projects | Research projects + Teaching | Job Hunt + Freelance + Learning |
| **Search** | Cross-domain (tasks + notes) | Cross-domain (papers + notes) | Cross-domain (apps + notes) |
| **Daily Overview** | Morning + Evening review | Morning + Evening review | Morning + Evening review |
| **AI Organizer** | Daily briefing + NL parse | Daily briefing + NL parse | Daily briefing + NL parse |

---

## Key Design Implications

| Insight | Product Decision Impact |
|---------|------------------------|
| All 3 personas need **domain-filtered but cross-domain-visible** Tasks | PD-001: Single Task entity with `domain` enum + `contextId` |
| All 3 need **encrypted private notes** with biometric gate | PD-010: AES-256-GCM + BiometricPrompt |
| All 3 use **Chelleh for daily habits**, but want **milestone goals** | PD-002: Chelleh for streaks + Personal Projects for milestone goals |
| All 3 need **Meeting Notes → Action Items → Tasks** flow | Work Vertical: Meeting Notes with action-item extraction |
| All 3 review **Daily Overview** morning + evening | Daily Overview = core screen in Unified Navigation Shell |
| All 3 use **AI for NL parsing + daily briefing**, not autonomous actions | PD-003: AI = Assistive Organizer only |
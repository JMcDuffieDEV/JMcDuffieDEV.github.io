# Professional Self-Assessment

I'm Joseph McDuffie, a computer science student finishing my Bachelor of Science at SNHU. Business has always been my passion, and I've long enjoyed building software for other people. I started this degree to learn how software development is structured and to hold my own code to professional standards. My goal now is software-focused business development: a role where I can talk credibly with engineers and clients, understand how the software really works, and match a solution to what a client needs.

## What the program and this portfolio changed

I came in thinking the degree would polish skills I already had. It did more than that. Courses in design, algorithms, databases and security gave me a disciplined way of building that teaching myself hadn't. While I was studying, AI tools changed the industry, and I saw that writing code is no longer the scarce skill. Understanding the problem, choosing a sound design, judging quality and explaining value are. Putting this portfolio together made that concrete, because I had to go back to work that already ran, find what was wrong with it, and explain why each fix was worth doing. Instructor feedback pushed that further: it led me to close two limits in the course planner and a username leak in the login screen, and to write down the trade-offs I'd made.

## Working in a team

In CS 250 I took the Tester role on a Scrum team project. Moving testing from the end of a project to something continuous only worked with constant communication with the developers, the Product Owner and the Scrum Master, using events like the Daily Scrum and shared information radiators to raise blockers early. I also wrote to the Product Owner to pin down unclear user stories before I turned them into test cases. In CS 330 I reviewed a classmate's 3D scene and gave specific feedback with a concrete next step. For this capstone I reviewed my own code against a checklist, and I write comments and READMEs so that the next person can follow my reasoning.

## Communicating with stakeholders

In CS 255 I turned a client interview for DriverPass into requirements, UML diagrams and a client presentation, so that everything in the design traced back to what the client asked for. In CS 305 I wrote a vulnerability assessment for a financial planning company, Artemis Financial, which meant explaining technical risk in terms of what it could cost the business and its customers. That's the habit I want to carry into business development: say what changes, why it matters, and what it costs.

## Data structures and algorithms

In CS 300 I compared data structures and chose a hash table for a course advising program. In CS 370 I worked on a reinforcement learning agent that finds a path to a treasure. What I value most is measuring instead of assuming. When I benchmarked my improved hash table, it was much faster at large sizes and slower at very small ones, and I reported both.

## Software engineering and databases

In CS 320 I built appointment, contact and task services with unit tests. In CS 340 I wrote a Python module for create, read, update and delete operations on a MongoDB database. In CS 465 I built a full stack travel site with MongoDB, Express, Angular and Node.js. In my own time I've taught myself prompt engineering and how to design AI-assisted systems, and I'm building a CNC application meant to reduce material waste.

## Security

I've learned to start from the attacker's side. I ask what a person could try, check whether it works, fix what I can, and write down what I didn't fix. CS 305 gave me that lens through secure coding and dependency checks, and I applied it to all three artifacts here: validating input, limiting file contents, strengthening password storage and slowing down password guessing.

## The artifacts in this portfolio

The three enhancements come from two earlier projects, and each shows a different side of how I work.

- **Software design and engineering: EventTracker (Android, Kotlin, CS 360).** I separated the screens from the business rules, centralized input checks, made date handling strict, and replaced a placeholder test with 38 unit tests.
- **Algorithms and data structures: ABCU Course Planner (C++, CS 300).** I replaced a weak hash function and a fixed-size table, fixed a prerequisite bug, and added cycle detection and a valid study order, checked by 2,061 test checks and a benchmark.
- **Databases: the EventTracker data layer (SQLite, CS 360).** I replaced an upgrade that deleted every table with safe migrations, added an index, hardened password storage and login, and listed 12 ways the app could be abused.

EventTracker appears twice on purpose. It let me show application design and then go underneath it to the data that the design protects. Together with the course planner, the three show that I can restructure code, pick and measure an algorithm, and protect people's data, and that I can explain each choice, including its limits.

# ABCU Course Planner (CS 499 Enhancement Two)

A console program for advisors. It loads a CSV of courses, lists them in order,
shows one course with its prerequisites, and prints an order in which every
course can be taken after its prerequisites.

Originally written for CS 300 (`../original/ProjectTwo.cpp`). The enhanced
version is in this folder.

## Files

| File | What it is |
|---|---|
| `CoursePlanner.hpp` | The hash table, input validation, prerequisite checking, cycle detection and study ordering |
| `ProjectTwo.cpp` | The menu |
| `tests.cpp` | 2,067 checks covering hashing, bad input, quoted titles, the prerequisite bug and cycles |
| `benchmark.cpp` | Times the original table and checks against the new ones; output is in `benchmark_results.txt` |
| `PSEUDOCODE.md` | Design options compared, and pseudocode for the new algorithms |
| `ABCU_Advising_Program_Input.csv` | The sample course file |
| `edge_cases_demo.csv` | A file with a missing prerequisite chain and a circular chain, for trying the validation |

## Build and run

You need a C++17 compiler (g++ or clang++).

```
g++ -std=c++17 -Wall -Wextra -O2 ProjectTwo.cpp -o planner
g++ -std=c++17 -Wall -Wextra -O2 tests.cpp -o tests
g++ -std=c++17 -O2 benchmark.cpp -o benchmark
```

Run `./planner`, choose 1, and type `ABCU_Advising_Program_Input.csv`.
Run `./tests` from this folder (it reads the sample CSV). It exits with 0 when
everything passes.

## Input format

One course per line: `COURSENUMBER,Title,prerequisite,prerequisite`.
Course numbers are 1 to 12 letters or digits and are not case sensitive.
Trailing commas and Windows line endings are fine.

## What changed from the original

1. **Hash function.** The character-sum hash is replaced with FNV-1a, so
   CSCI301 and CSCI310 no longer collide.
2. **Growing table.** The fixed 179 buckets are replaced with a table that
   doubles when it passes a 0.75 load factor.
3. **Prerequisite bug fixed.** A course used to load if its prerequisite was
   listed in the file, even if that prerequisite was itself rejected. Now the
   rejection spreads down the chain.
4. **Fast prerequisite check.** The list scan is replaced with lookups, so
   loading is O(V + E) instead of O(V x E).
5. **Circular prerequisites** are detected, reported with an example cycle, and
   rejected.
6. **Study order** (new menu option 4): a valid order to take the courses in.
7. **Input checks:** length limits, valid characters, no repeated or too many
   prerequisites, and duplicate course numbers are reported.
8. **Smaller fixes:** loading a second file clears the first, file names with
   spaces work, and the menu stops when input ends instead of looping forever.

## Known limits

- A file can have at most 100,000 lines. A longer file is refused.
- A title that contains a comma must be wrapped in double quotes.
- A quoted field cannot continue onto a second line.
- The benchmark numbers are from a single run on one computer, so they will
  vary a little.

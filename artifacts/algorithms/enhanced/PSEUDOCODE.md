# Pseudocode and design trade-offs

## 1. Which hash table design?

| Option | Speed | Memory | Simplicity | Verdict |
|---|---|---|---|---|
| **Original:** chaining, 179 fixed buckets, character-sum hash | Fast at first, then each lookup scans a longer and longer chain (longest chain was 2,561 at 100,000 courses). Anagram-like numbers (CSCI301 / CSCI310) always collide. | Small and fixed | Very simple | Fine for 8 courses, does not scale |
| **Chosen:** chaining, FNV-1a hash, doubles when load factor is over 0.75 | Chains stay short (longest was 6 at 100,000 courses). Rehash cost is spread out, since doubling means each course is moved O(1) times on average. | A little more (spare buckets) | Only slightly more code than the original | Best fit |
| Open addressing (linear probing) | Fastest in cache terms, but clusters form as it fills, and deleting needs tombstones | Least | More delicate: deleting and resizing are easy to get wrong | Not needed, since this program never deletes |
| Balanced tree (`std::map`) | O(log n) and keeps courses sorted | Moderate | Simple if the library is used | Gives sorted output for free, but lookups are the main operation here and Project One chose a hash table for that reason |

## 2. HashTable

```
HashKey(key)
    hash = 2166136261
    FOR each character c in key
        hash = hash XOR (c as unsigned)
        hash = hash * 16777619        (wraps at 32 bits)
    RETURN hash

Insert(course)
    index = HashKey(course.number) MOD bucketCount
    FOR each existing course in bucket[index]
        IF existing.number == course.number
            replace it; RETURN false
    append course to bucket[index]; count = count + 1
    IF count / bucketCount > 0.75
        Rehash(bucketCount * 2)
    RETURN true

Rehash(newCount)
    create newCount empty buckets
    FOR each course in every old bucket
        move it to bucket[HashKey(course.number) MOD newCount]
    replace the old buckets with the new ones

Search(number)
    index = HashKey(number) MOD bucketCount
    FOR each course in bucket[index]
        IF course.number == number RETURN it
    RETURN not found
```

## 3. LoadCourses (validation and ordering)

```
LoadCourses(input, table)
    table.Clear()

    Step 1: parse
    FOR each non-blank line
        reject if line is too long
        split on commas; need course number and title
        uppercase the course number; reject if not 1-12 letters/digits
        reject if title is empty, too long, or has control characters
        FOR each remaining token
            skip empty ones (trailing commas)
            uppercase; reject the line if not a valid course number
            skip repeats
        reject if more than 10 prerequisites
        IF course number already seen: warn, later line replaces earlier
        remember the course in candidates

    Step 2: drop courses whose prerequisites cannot be met
    FOR each candidate course, FOR each prerequisite p
        add course to dependents[p]
        IF p is not a candidate: drop course
    WHILE there are dropped courses to visit
        take one; drop every course in dependents[it]     (a queue, so this
                                                          reaches the whole chain)

    Step 3: circular prerequisites (Kahn's algorithm)
    waitingOn[course] = number of prerequisites
    ready = min-heap of courses with waitingOn == 0
    WHILE ready is not empty
        course = smallest in ready
        append course to studyOrder
        FOR each dependent of course
            waitingOn[dependent] = waitingOn[dependent] - 1
            IF waitingOn[dependent] == 0 push dependent into ready
    Any accepted course not in studyOrder is in a cycle or needs one.
    To name a cycle: from such a course, keep following a prerequisite that
    is not in studyOrder until a course repeats. The repeat closes the cycle.

    Step 4
    insert every course in studyOrder into the table
```

Cost: steps 2 and 3 each visit every course and every prerequisite link once, so
O(V + E). The original scanned a list for each prerequisite: O(V x E).

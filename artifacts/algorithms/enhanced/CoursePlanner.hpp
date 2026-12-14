//============================================================================
// CoursePlanner.hpp
// Author      : Joseph McDuffie
// Course      : CS 499 - Enhancement Two: Algorithms and Data Structures
// Description : Data structures and algorithms behind the ABCU course
//               planner. This header holds everything that is not menu or
//               console code so it can be unit tested and benchmarked:
//
//                 * HashTable  - separate chaining, FNV-1a hash, grows
//                                automatically when it gets crowded
//                 * LoadCourses - validates the input file and rejects any
//                                course that can never be taken
//                 * Kahn ordering - detects circular prerequisites and
//                                produces a valid order to take courses in
//
//               Changes from the original ProjectTwo.cpp are explained in
//               the comments next to the code that changed.
//============================================================================

#ifndef COURSE_PLANNER_HPP
#define COURSE_PLANNER_HPP

#include <algorithm>
#include <cctype>
#include <cstddef>
#include <cstdint>
#include <functional>
#include <istream>
#include <queue>
#include <sstream>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <vector>

namespace planner {

// Limits on what we accept from the input file. A file is outside input, so
// it should not be able to make the program use unlimited memory or print
// control characters. Anything over a limit is rejected with a message.
const std::size_t kMaxLineLength = 500;
const std::size_t kMaxIdLength = 12;
const std::size_t kMaxTitleLength = 100;
const std::size_t kMaxPrerequisites = 10;
const std::size_t kMaxLines = 100000;

// Holds all of the data for a single course.
struct Course {
    std::string courseNumber;
    std::string title;
    std::vector<std::string> prerequisites;
};

//----------------------------------------------------------------------------
// Hash table with separate chaining that grows as it fills up.
//
// Original problems this fixes:
//   1. The old hash added up the character codes, so CSCI301 and CSCI310
//      (same letters, different order) always landed in the same bucket.
//   2. The old table was fixed at 179 buckets, so chains got longer and
//      longer as courses were added.
//----------------------------------------------------------------------------
class HashTable {
public:
    explicit HashTable(std::size_t initialBuckets = 16)
        : buckets_(initialBuckets < 1 ? 1 : initialBuckets), count_(0) {}

    // FNV-1a, 32 bit. Every character is mixed in with a multiply, so the
    // position of a character matters and not just its value.
    // The cast to unsigned char keeps characters above 127 from turning
    // into negative numbers.
    static std::uint32_t HashKey(const std::string& key) {
        std::uint32_t hash = 2166136261u;
        for (std::size_t i = 0; i < key.size(); ++i) {
            hash ^= static_cast<unsigned char>(key[i]);
            hash *= 16777619u;
        }
        return hash;
    }

    // Adds a course. Returns true if it is new, false if it replaced a
    // course that had the same course number.
    bool Insert(const Course& course) {
        std::size_t index = HashKey(course.courseNumber) % buckets_.size();
        for (std::size_t i = 0; i < buckets_[index].size(); ++i) {
            if (buckets_[index][i].courseNumber == course.courseNumber) {
                buckets_[index][i] = course;
                return false;
            }
        }
        buckets_[index].push_back(course);
        ++count_;
        // Keep the average chain short: double the table once there is
        // more than one course for every 0.75 of a bucket.
        if (static_cast<double>(count_) / buckets_.size() > kMaxLoadFactor) {
            Rehash(buckets_.size() * 2);
        }
        return true;
    }

    // Returns true and fills course if it exists.
    bool Search(const std::string& courseNumber, Course& course) const {
        std::size_t index = HashKey(courseNumber) % buckets_.size();
        for (std::size_t i = 0; i < buckets_[index].size(); ++i) {
            if (buckets_[index][i].courseNumber == courseNumber) {
                course = buckets_[index][i];
                return true;
            }
        }
        return false;
    }

    bool Contains(const std::string& courseNumber) const {
        Course ignored;
        return Search(courseNumber, ignored);
    }

    // Every course in the table, in no particular order.
    std::vector<Course> GetAllCourses() const {
        std::vector<Course> all;
        all.reserve(count_);
        for (std::size_t i = 0; i < buckets_.size(); ++i) {
            for (std::size_t j = 0; j < buckets_[i].size(); ++j) {
                all.push_back(buckets_[i][j]);
            }
        }
        return all;
    }

    // Empties the table so loading a second file does not mix with the
    // first one (the original program kept the old courses).
    void Clear() {
        buckets_.assign(16, std::vector<Course>());
        count_ = 0;
    }

    std::size_t Size() const { return count_; }
    std::size_t BucketCount() const { return buckets_.size(); }

    // Length of the longest chain, used by the tests and the benchmark to
    // show how well the hash spreads courses out.
    std::size_t LongestChain() const {
        std::size_t longest = 0;
        for (std::size_t i = 0; i < buckets_.size(); ++i) {
            longest = std::max(longest, buckets_[i].size());
        }
        return longest;
    }

private:
    static constexpr double kMaxLoadFactor = 0.75;

    // Builds a bigger table and moves every course into its new bucket.
    // Indexes depend on the table size, so every course must be re-placed.
    void Rehash(std::size_t newBucketCount) {
        std::vector<std::vector<Course>> bigger(newBucketCount);
        for (std::size_t i = 0; i < buckets_.size(); ++i) {
            for (std::size_t j = 0; j < buckets_[i].size(); ++j) {
                std::size_t index =
                    HashKey(buckets_[i][j].courseNumber) % newBucketCount;
                bigger[index].push_back(std::move(buckets_[i][j]));
            }
        }
        buckets_.swap(bigger);
    }

    std::vector<std::vector<Course>> buckets_;
    std::size_t count_;
};

//----------------------------------------------------------------------------
// Small text helpers
//----------------------------------------------------------------------------
inline std::string Trim(const std::string& str) {
    std::size_t first = str.find_first_not_of(" \t\r\n");
    if (first == std::string::npos) {
        return "";
    }
    std::size_t last = str.find_last_not_of(" \t\r\n");
    return str.substr(first, last - first + 1);
}

inline std::string ToUpper(std::string str) {
    for (std::size_t i = 0; i < str.size(); ++i) {
        str[i] = static_cast<char>(std::toupper(static_cast<unsigned char>(str[i])));
    }
    return str;
}

// Splits one CSV line into trimmed fields. A field wrapped in double quotes
// may contain commas, and "" inside it means one quote character. Returns
// false if a quoted field is never closed.
inline bool SplitCsv(const std::string& line, std::vector<std::string>& tokens) {
    std::string token;
    bool quoted = false;
    for (std::size_t i = 0; i < line.size(); ++i) {
        const char c = line[i];
        if (quoted) {
            if (c != '"') {
                token += c;
            } else if (i + 1 < line.size() && line[i + 1] == '"') {
                token += '"';
                ++i;
            } else {
                quoted = false;
            }
        } else if (c == '"' && Trim(token).empty()) {
            quoted = true;
        } else if (c == ',') {
            tokens.push_back(Trim(token));
            token.clear();
        } else {
            token += c;
        }
    }
    tokens.push_back(Trim(token));
    return !quoted;
}

// A course number is 1 to 12 letters or digits and nothing else.
inline bool IsValidCourseNumber(const std::string& id) {
    if (id.empty() || id.size() > kMaxIdLength) {
        return false;
    }
    for (std::size_t i = 0; i < id.size(); ++i) {
        if (!std::isalnum(static_cast<unsigned char>(id[i]))) {
            return false;
        }
    }
    return true;
}

// A title has to have text, stay under the limit, and not contain
// control characters.
inline bool IsValidTitle(const std::string& title) {
    if (title.empty() || title.size() > kMaxTitleLength) {
        return false;
    }
    for (std::size_t i = 0; i < title.size(); ++i) {
        if (static_cast<unsigned char>(title[i]) < 32) {
            return false;
        }
    }
    return true;
}

//----------------------------------------------------------------------------
// Loading and validation
//----------------------------------------------------------------------------
struct LoadReport {
    std::size_t linesRead = 0;
    std::size_t loaded = 0;
    std::size_t rejected = 0;
    std::vector<std::string> messages;    // one entry per problem found
    std::vector<std::string> studyOrder;  // valid order to take the courses
};

// Reads courses from a stream and fills the table with the ones that are
// valid AND can actually be taken. The work happens in four steps:
//
//   1. Parse every line. Bad lines are rejected here.
//   2. Reject courses with a prerequisite that does not exist. Then reject
//      every course that needs a rejected course, and so on down the chain.
//      (The original only checked that the prerequisite was written in the
//      file, so a course could pass by listing a course that was itself
//      rejected and never loaded. This was the bug found in the review.)
//   3. Reject circular prerequisites with Kahn's algorithm. The order it
//      builds is the valid order for taking the courses.
//   4. Put the surviving courses in the hash table.
//
// Cost: O(V + E) for steps 2 and 3, where V is the number of courses and E
// is the number of prerequisite links. The original scanned a list for every
// prerequisite, which is O(V * E).
inline LoadReport LoadCourses(std::istream& in, HashTable& table) {
    LoadReport report;
    table.Clear();

    std::vector<std::string> fileOrder;               // ids in file order
    std::unordered_map<std::string, Course> candidates;

    // ---- Step 1: parse and validate each line ---------------------------
    std::string line;
    std::size_t lineNumber = 0;
    while (std::getline(in, line)) {
        ++lineNumber;
        // Stop instead of loading part of an oversized file, which could
        // leave courses without their prerequisites.
        if (lineNumber > kMaxLines) {
            report.messages.push_back("File has more than " + std::to_string(kMaxLines) +
                                      " lines, nothing was loaded");
            return report;
        }
        std::string text = Trim(line);
        if (text.empty()) {
            continue;
        }
        ++report.linesRead;

        std::string where = "Line " + std::to_string(lineNumber) + ": ";
        std::string problem;

        if (text.size() > kMaxLineLength) {
            problem = "line is longer than " + std::to_string(kMaxLineLength) + " characters";
        }

        Course course;
        if (problem.empty()) {
            std::vector<std::string> tokens;
            if (!SplitCsv(text, tokens)) {
                problem = "quoted field is never closed";
            } else if (tokens.size() < 2) {
                problem = "missing course number or title";
            } else {
                course.courseNumber = ToUpper(tokens[0]);
                course.title = tokens[1];
                if (!IsValidCourseNumber(course.courseNumber)) {
                    problem = "course number '" + tokens[0] +
                              "' must be 1 to " + std::to_string(kMaxIdLength) +
                              " letters or digits";
                } else if (!IsValidTitle(course.title)) {
                    problem = "title is empty, too long, or has invalid characters";
                }
                for (std::size_t j = 2; problem.empty() && j < tokens.size(); ++j) {
                    // Trailing commas leave empty tokens. Those are not
                    // prerequisites, so skip them.
                    if (tokens[j].empty()) {
                        continue;
                    }
                    std::string prereq = ToUpper(tokens[j]);
                    if (!IsValidCourseNumber(prereq)) {
                        problem = "prerequisite '" + tokens[j] + "' is not a valid course number";
                    } else if (std::find(course.prerequisites.begin(),
                                         course.prerequisites.end(), prereq) ==
                               course.prerequisites.end()) {
                        course.prerequisites.push_back(prereq);
                    }
                }
                if (problem.empty() && course.prerequisites.size() > kMaxPrerequisites) {
                    problem = "more than " + std::to_string(kMaxPrerequisites) + " prerequisites";
                }
            }
        }

        if (!problem.empty()) {
            ++report.rejected;
            report.messages.push_back(where + problem);
            continue;
        }

        if (candidates.count(course.courseNumber) > 0) {
            report.messages.push_back(where + "duplicate course " + course.courseNumber +
                                      ", the later line replaces the earlier one");
        } else {
            fileOrder.push_back(course.courseNumber);
        }
        candidates[course.courseNumber] = course;
    }

    // ---- Step 2: reject courses whose prerequisites cannot be satisfied --
    // dependents[p] lists every course that requires p. When a course is
    // dropped we walk this list to drop everything that needed it.
    std::unordered_map<std::string, std::vector<std::string>> dependents;
    std::unordered_set<std::string> dropped;
    std::queue<std::string> toVisit;

    auto drop = [&](const std::string& id, const std::string& reason) {
        if (dropped.insert(id).second) {
            ++report.rejected;
            report.messages.push_back("Course " + id + " not loaded: " + reason);
            toVisit.push(id);
        }
    };

    for (std::size_t i = 0; i < fileOrder.size(); ++i) {
        const Course& course = candidates[fileOrder[i]];
        for (std::size_t j = 0; j < course.prerequisites.size(); ++j) {
            const std::string& prereq = course.prerequisites[j];
            dependents[prereq].push_back(course.courseNumber);
            if (candidates.count(prereq) == 0) {
                drop(course.courseNumber, "prerequisite " + prereq + " does not exist in the file");
            }
        }
    }
    while (!toVisit.empty()) {
        std::string id = toVisit.front();
        toVisit.pop();
        std::unordered_map<std::string, std::vector<std::string>>::iterator it = dependents.find(id);
        if (it == dependents.end()) {
            continue;
        }
        for (std::size_t i = 0; i < it->second.size(); ++i) {
            drop(it->second[i], "its prerequisite " + id + " was not loaded");
        }
    }

    // ---- Step 3: find circular prerequisites and build the study order ---
    std::unordered_map<std::string, std::size_t> waitingOn;  // unmet prerequisites
    std::unordered_set<std::string> accepted;
    for (std::size_t i = 0; i < fileOrder.size(); ++i) {
        if (dropped.count(fileOrder[i]) == 0) {
            accepted.insert(fileOrder[i]);
            waitingOn[fileOrder[i]] = candidates[fileOrder[i]].prerequisites.size();
        }
    }

    // A min-heap makes the order predictable: when several courses are
    // ready at once, the lowest course number goes first.
    std::priority_queue<std::string, std::vector<std::string>, std::greater<std::string> > ready;
    for (std::size_t i = 0; i < fileOrder.size(); ++i) {
        if (accepted.count(fileOrder[i]) > 0 && waitingOn[fileOrder[i]] == 0) {
            ready.push(fileOrder[i]);
        }
    }
    std::unordered_set<std::string> placed;
    while (!ready.empty()) {
        std::string id = ready.top();
        ready.pop();
        report.studyOrder.push_back(id);
        placed.insert(id);
        std::unordered_map<std::string, std::vector<std::string>>::iterator it = dependents.find(id);
        if (it == dependents.end()) {
            continue;
        }
        for (std::size_t i = 0; i < it->second.size(); ++i) {
            const std::string& next = it->second[i];
            if (accepted.count(next) > 0 && --waitingOn[next] == 0) {
                ready.push(next);
            }
        }
    }

    // Anything accepted but not placed is in a circular prerequisite chain
    // or needs a course that is. Every one of those has at least one
    // unplaced prerequisite, so following that link from any of them must
    // eventually repeat a course. That repeat is the cycle we report.
    std::unordered_set<std::string> explained;
    for (std::size_t i = 0; i < fileOrder.size(); ++i) {
        const std::string& start = fileOrder[i];
        if (accepted.count(start) == 0 || placed.count(start) > 0) {
            continue;
        }
        if (explained.count(start) == 0) {
            std::vector<std::string> path;
            std::unordered_map<std::string, std::size_t> position;
            std::string current = start;
            while (explained.count(current) == 0 && position.count(current) == 0) {
                position[current] = path.size();
                path.push_back(current);
                const Course& c = candidates[current];
                std::string next;
                for (std::size_t j = 0; j < c.prerequisites.size(); ++j) {
                    if (placed.count(c.prerequisites[j]) == 0) {
                        next = c.prerequisites[j];
                        break;
                    }
                }
                if (next.empty()) {
                    break;  // cannot happen, but never index with an empty id
                }
                current = next;
            }
            if (position.count(current) > 0) {
                std::string cycle;
                for (std::size_t j = position[current]; j < path.size(); ++j) {
                    cycle += path[j] + " requires ";
                }
                cycle += current;
                report.messages.push_back("Circular prerequisite found: " + cycle);
            }
            for (std::size_t j = 0; j < path.size(); ++j) {
                explained.insert(path[j]);
            }
        }
        ++report.rejected;
        report.messages.push_back("Course " + start +
                                  " not loaded: it is part of, or depends on, a circular prerequisite chain");
    }

    // ---- Step 4: store the courses that can really be taken -------------
    for (std::size_t i = 0; i < report.studyOrder.size(); ++i) {
        table.Insert(candidates[report.studyOrder[i]]);
    }
    report.loaded = report.studyOrder.size();
    return report;
}

}  // namespace planner

#endif  // COURSE_PLANNER_HPP

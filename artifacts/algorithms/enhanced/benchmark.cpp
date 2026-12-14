//============================================================================
// benchmark.cpp - times the original data structure against the new one
// Build: g++ -std=c++17 -O2 benchmark.cpp -o benchmark
// Run  : ./benchmark
//
// The LegacyTable and legacyValidate code below is copied from the original
// ProjectTwo.cpp (fixed 179 buckets, character-sum hash, prerequisites
// checked by scanning a list) so the two can be compared on the same data.
//============================================================================

#include <chrono>
#include <iomanip>
#include <iostream>
#include <random>
#include <set>
#include <sstream>

#include "CoursePlanner.hpp"

using namespace std;
using namespace planner;
using Clock = chrono::steady_clock;

// ---- the original table, unchanged in behavior ----------------------------
class LegacyTable {
    static const unsigned int TABLE_SIZE = 179;
    vector<vector<Course>> buckets;
    unsigned int hash(const string& courseNumber) const {
        unsigned int sum = 0;
        for (unsigned int i = 0; i < courseNumber.length(); i++) sum += (unsigned int)courseNumber[i];
        return sum % TABLE_SIZE;
    }
public:
    LegacyTable() { buckets.resize(TABLE_SIZE); }
    void Insert(const Course& course) {
        unsigned int index = hash(course.courseNumber);
        for (unsigned int i = 0; i < buckets[index].size(); i++) {
            if (buckets[index][i].courseNumber == course.courseNumber) { buckets[index][i] = course; return; }
        }
        buckets[index].push_back(course);
    }
    bool Search(const string& courseNumber, Course& course) const {
        unsigned int index = hash(courseNumber);
        for (unsigned int i = 0; i < buckets[index].size(); i++) {
            if (buckets[index][i].courseNumber == courseNumber) { course = buckets[index][i]; return true; }
        }
        return false;
    }
    size_t LongestChain() const {
        size_t longest = 0;
        for (unsigned int i = 0; i < TABLE_SIZE; i++) longest = max(longest, buckets[i].size());
        return longest;
    }
};

// the original prerequisite check: scan the whole list for every prerequisite
static size_t legacyValidate(const vector<Course>& courses) {
    vector<string> allCourseNumbers;
    for (size_t i = 0; i < courses.size(); i++) allCourseNumbers.push_back(courses[i].courseNumber);
    size_t valid = 0;
    for (size_t i = 0; i < courses.size(); i++) {
        bool ok = true;
        for (size_t j = 0; j < courses[i].prerequisites.size(); j++) {
            bool found = false;
            for (size_t k = 0; k < allCourseNumbers.size(); k++) {
                if (allCourseNumbers[k] == courses[i].prerequisites[j]) { found = true; break; }
            }
            if (!found) ok = false;
        }
        if (ok) valid++;
    }
    return valid;
}

static double ms(Clock::time_point a, Clock::time_point b) {
    return chrono::duration<double, milli>(b - a).count();
}

// Makes n unique course numbers like "QKZB417". Each course (except the
// first few) requires two earlier courses, so the data is a valid graph.
static vector<Course> makeCourses(size_t n) {
    mt19937 rng(12345);  // fixed seed so every run uses the same data
    set<string> used;
    vector<Course> courses;
    while (courses.size() < n) {
        string id;
        for (int i = 0; i < 4; i++) id += char('A' + rng() % 26);
        id += to_string(100 + rng() % 900);
        if (!used.insert(id).second) continue;
        Course c;
        c.courseNumber = id;
        c.title = "Course " + id;
        if (courses.size() >= 2) {
            c.prerequisites.push_back(courses[rng() % courses.size()].courseNumber);
            c.prerequisites.push_back(courses[rng() % courses.size()].courseNumber);
            if (c.prerequisites[0] == c.prerequisites[1]) c.prerequisites.pop_back();
        }
        courses.push_back(c);
    }
    return courses;
}

int main() {
    const size_t sizes[] = {200, 2000, 20000, 100000};

    cout << "Hash table: insert every course, then search for every course\n";
    cout << left << setw(9) << "courses" << setw(12) << "version" << setw(14) << "insert (ms)"
         << setw(14) << "search (ms)" << setw(16) << "longest chain" << "\n";
    for (size_t n : sizes) {
        vector<Course> courses = makeCourses(n);

        LegacyTable legacy;
        auto a = Clock::now();
        for (auto& c : courses) legacy.Insert(c);
        auto b = Clock::now();
        size_t found = 0;
        Course out;
        for (auto& c : courses) found += legacy.Search(c.courseNumber, out);
        auto d = Clock::now();
        cout << left << setw(9) << n << setw(12) << "original" << setw(14) << fixed << setprecision(2) << ms(a, b)
             << setw(14) << ms(b, d) << setw(16) << legacy.LongestChain() << (found == n ? "" : " (MISSING)") << "\n";

        HashTable fresh;
        a = Clock::now();
        for (auto& c : courses) fresh.Insert(c);
        b = Clock::now();
        found = 0;
        for (auto& c : courses) found += fresh.Search(c.courseNumber, out);
        d = Clock::now();
        cout << left << setw(9) << "" << setw(12) << "enhanced" << setw(14) << ms(a, b)
             << setw(14) << ms(b, d) << setw(16) << fresh.LongestChain() << (found == n ? "" : " (MISSING)") << "\n";
    }

    cout << "\nLoading and validating prerequisites (original scan vs new LoadCourses)\n";
    cout << left << setw(9) << "courses" << setw(18) << "original (ms)" << setw(18) << "enhanced (ms)" << "\n";
    const size_t loadSizes[] = {200, 2000, 20000};
    for (size_t n : loadSizes) {
        vector<Course> courses = makeCourses(n);
        ostringstream text;
        for (auto& c : courses) {
            text << c.courseNumber << "," << c.title;
            for (auto& p : c.prerequisites) text << "," << p;
            text << "\n";
        }

        auto a = Clock::now();
        size_t valid = legacyValidate(courses);
        auto b = Clock::now();

        istringstream in(text.str());
        HashTable table;
        LoadReport r = LoadCourses(in, table);
        auto d = Clock::now();
        cout << left << setw(9) << n << setw(18) << fixed << setprecision(2) << ms(a, b)
             << setw(18) << ms(b, d) << (valid == r.loaded ? "" : " (counts differ)") << "\n";
    }
    return 0;
}

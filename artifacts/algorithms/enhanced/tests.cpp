//============================================================================
// tests.cpp - unit tests for CoursePlanner.hpp
// Build: g++ -std=c++17 -Wall -Wextra -O2 tests.cpp -o tests
// Run  : ./tests          (exit code 0 means every test passed)
//============================================================================

#include <fstream>
#include <iostream>
#include <set>
#include <sstream>

#include "CoursePlanner.hpp"

using namespace planner;
using namespace std;

static int checks = 0;
static int failures = 0;

#define CHECK(condition)                                                      \
    do {                                                                      \
        ++checks;                                                             \
        if (!(condition)) {                                                   \
            ++failures;                                                       \
            cout << "  FAILED line " << __LINE__ << ": " #condition << endl;  \
        }                                                                     \
    } while (0)

static LoadReport load(const string& text, HashTable& table) {
    istringstream in(text);
    return LoadReport(LoadCourses(in, table));
}

static bool hasMessage(const LoadReport& r, const string& part) {
    for (size_t i = 0; i < r.messages.size(); ++i) {
        if (r.messages[i].find(part) != string::npos) {
            return true;
        }
    }
    return false;
}

// every course must appear after all of its prerequisites
static bool orderIsValid(const LoadReport& r, const HashTable& table) {
    set<string> seen;
    for (size_t i = 0; i < r.studyOrder.size(); ++i) {
        Course c;
        if (!table.Search(r.studyOrder[i], c)) {
            return false;
        }
        for (size_t j = 0; j < c.prerequisites.size(); ++j) {
            if (seen.count(c.prerequisites[j]) == 0) {
                return false;
            }
        }
        seen.insert(c.courseNumber);
    }
    return true;
}

// the original hash from ProjectTwo.cpp, kept here to show why it was replaced
static unsigned legacyHash(const string& s) {
    unsigned sum = 0;
    for (size_t i = 0; i < s.size(); ++i) sum += (unsigned)s[i];
    return sum % 179;
}

static void testHashing() {
    cout << "hash table" << endl;
    // the problem found in the code review
    CHECK(legacyHash("CSCI301") == legacyHash("CSCI310"));
    CHECK(HashTable::HashKey("CSCI301") != HashTable::HashKey("CSCI310"));

    HashTable t;
    size_t startBuckets = t.BucketCount();
    for (int i = 0; i < 2000; ++i) {
        Course c;
        c.courseNumber = "CS" + to_string(1000 + i);
        c.title = "Course " + to_string(i);
        CHECK(t.Insert(c));
    }
    CHECK(t.Size() == 2000);
    CHECK(t.BucketCount() > startBuckets);              // it grew
    CHECK(t.LongestChain() <= 10);                      // and stayed spread out
    bool allFound = true;
    for (int i = 0; i < 2000; ++i) {
        Course c;
        if (!t.Search("CS" + to_string(1000 + i), c) || c.title != "Course " + to_string(i)) {
            allFound = false;
        }
    }
    CHECK(allFound);                                    // nothing lost in the rehash
    CHECK(!t.Contains("NOPE100"));

    // inserting the same number again replaces it instead of adding
    Course again;
    again.courseNumber = "CS1000";
    again.title = "Changed";
    CHECK(!t.Insert(again));
    CHECK(t.Size() == 2000);
    Course found;
    CHECK(t.Search("CS1000", found) && found.title == "Changed");

    t.Clear();
    CHECK(t.Size() == 0 && !t.Contains("CS1001"));
}

static void testSampleFile() {
    cout << "sample file" << endl;
    ifstream in("ABCU_Advising_Program_Input.csv");
    CHECK(in.is_open());
    HashTable t;
    LoadReport r = LoadCourses(in, t);
    CHECK(r.loaded == 8);
    CHECK(r.rejected == 0);
    CHECK(t.Size() == 8);
    CHECK(orderIsValid(r, t));
    Course c;
    CHECK(t.Search("CSCI400", c) && c.prerequisites.size() == 2);
    CHECK(t.Search("MATH201", c) && c.prerequisites.empty());  // trailing commas
}

static void testEmptyAndBlank() {
    cout << "empty and blank input" << endl;
    HashTable t;
    LoadReport r = load("", t);
    CHECK(r.linesRead == 0 && r.loaded == 0 && r.rejected == 0);
    r = load("\n\n   \r\n", t);
    CHECK(r.linesRead == 0 && r.loaded == 0);
}

static void testMalformedRows() {
    cout << "malformed rows" << endl;
    HashTable t;
    string text =
        "CSCI100,Intro\n"
        "CSCI101\n"                          // no title
        "CSCI102,\n"                         // empty title
        ",No Number\n"                       // no course number
        "CS I103,Spaces In Number\n"         // invalid characters
        "CSCI104;Wrong,Delimiter\n"          // semicolon is not a delimiter
        "CSCI105,Ok,CSCI100\n";
    LoadReport r = load(text, t);
    CHECK(r.loaded == 2);
    CHECK(r.rejected == 5);
    CHECK(t.Contains("CSCI100") && t.Contains("CSCI105"));
    CHECK(!t.Contains("CSCI101"));
    CHECK(hasMessage(r, "Line 2"));
    CHECK(hasMessage(r, "Line 5"));

    // over the limits
    HashTable t2;
    string longTitle(kMaxTitleLength + 1, 'x');
    string longId(kMaxIdLength + 1, 'A');
    string manyPrereqs = "TOP100,Many";
    string base;
    for (size_t i = 0; i <= kMaxPrerequisites; ++i) {
        string id = "P" + to_string(100 + i);
        manyPrereqs += "," + id;
        base += id + ",Prereq " + id + "\n";
    }
    string limits = base + manyPrereqs + "\nA100," + longTitle + "\n" + longId + ",Title\n" +
                    string(kMaxLineLength + 10, 'z') + "\n";
    r = load(limits, t2);
    CHECK(!t2.Contains("TOP100"));
    CHECK(!t2.Contains("A100"));
    CHECK(r.loaded == kMaxPrerequisites + 1);   // only the plain prerequisites
    CHECK(hasMessage(r, "more than"));
    CHECK(hasMessage(r, "longer than"));

    // control character in a title
    HashTable t3;
    r = load(string("A100,Bad") + char(7) + "Title\n", t3);
    CHECK(r.loaded == 0 && r.rejected == 1);
}

static void testDuplicates() {
    cout << "duplicate courses" << endl;
    HashTable t;
    LoadReport r = load("CSCI100,First\nCSCI100,Second\nCSCI101,Other,CSCI100,CSCI100\n", t);
    CHECK(r.loaded == 2);
    Course c;
    CHECK(t.Search("CSCI100", c) && c.title == "Second");
    CHECK(t.Search("CSCI101", c) && c.prerequisites.size() == 1);  // repeated prerequisite removed
    CHECK(hasMessage(r, "duplicate course CSCI100"));
}

static void testLineEndingsAndCase() {
    cout << "windows line endings and lowercase" << endl;
    HashTable t;
    LoadReport r = load("csci100,Intro,,\r\ncsci101,Next,csci100\r\n", t);
    CHECK(r.loaded == 2);
    Course c;
    CHECK(t.Search("CSCI101", c) && c.prerequisites.size() == 1 && c.prerequisites[0] == "CSCI100");
}

static void testPrerequisiteBug() {
    cout << "prerequisite that was itself rejected (bug from the code review)" << endl;
    HashTable t;
    // B needs a course that does not exist, so B is rejected. C needs B and
    // D needs C. The original program loaded C and D because B was "in the file".
    LoadReport r = load("A100,A\nB100,B,GHOST100\nC100,C,B100\nD100,D,C100\nE100,E,A100\n", t);
    CHECK(t.Contains("A100") && t.Contains("E100"));
    CHECK(!t.Contains("B100"));
    CHECK(!t.Contains("C100"));
    CHECK(!t.Contains("D100"));
    CHECK(r.loaded == 2 && r.rejected == 3);
    CHECK(hasMessage(r, "GHOST100"));
    CHECK(hasMessage(r, "its prerequisite B100 was not loaded"));
}

static void testCycles() {
    cout << "circular prerequisites" << endl;
    HashTable t;
    string text =
        "X100,X,Z100\n"      // X -> Z -> Y -> X is a cycle
        "Y100,Y,X100\n"
        "Z100,Z,Y100\n"
        "W100,W,X100\n"      // depends on the cycle
        "OK100,Fine\n"
        "OK200,Also fine,OK100\n";
    LoadReport r = load(text, t);
    CHECK(r.loaded == 2);
    CHECK(t.Contains("OK100") && t.Contains("OK200"));
    CHECK(!t.Contains("X100") && !t.Contains("W100"));
    CHECK(hasMessage(r, "Circular prerequisite found"));
    CHECK(hasMessage(r, "Course W100 not loaded"));

    // a course that requires itself
    HashTable t2;
    r = load("SELF100,Self,SELF100\nB100,B\n", t2);
    CHECK(r.loaded == 1 && !t2.Contains("SELF100"));
    CHECK(hasMessage(r, "SELF100 requires SELF100"));

    // two courses that require each other
    HashTable t3;
    r = load("A100,A,B100\nB100,B,A100\n", t3);
    CHECK(r.loaded == 0 && r.rejected == 2);
}

static void testStudyOrder() {
    cout << "study order" << endl;
    HashTable t;
    // listed out of order on purpose; a diamond shape: A -> B,C -> D
    LoadReport r = load("D400,D,B200,C300\nC300,C,A100\nB200,B,A100\nA100,A\n", t);
    CHECK(r.loaded == 4);
    CHECK(orderIsValid(r, t));
    CHECK(r.studyOrder[0] == "A100");
    CHECK(r.studyOrder[1] == "B200");   // ties go to the lowest course number
    CHECK(r.studyOrder[3] == "D400");

    // loading again replaces the old data
    r = load("Z900,Only\n", t);
    CHECK(t.Size() == 1 && !t.Contains("A100"));
}

static void testLargeChain() {
    cout << "long prerequisite chain (no stack problems)" << endl;
    HashTable t;
    ostringstream text;
    const int n = 20000;
    text << "C0,Course 0\n";
    for (int i = 1; i < n; ++i) {
        text << "C" << i << ",Course " << i << ",C" << (i - 1) << "\n";
    }
    LoadReport r = load(text.str(), t);
    CHECK(r.loaded == (size_t)n);
    CHECK(orderIsValid(r, t));
}

static void testQuotedFieldsAndLineLimit() {
    cout << "quoted titles and file line limit" << endl;
    HashTable t;
    Course c;
    LoadReport r = load("CS1,\"Data, Structures\"\nCS2,\"The \"\"Big\"\" O\",CS1\n", t);
    CHECK(r.loaded == 2 && r.rejected == 0);
    CHECK(t.Search("CS1", c) && c.title == "Data, Structures");
    CHECK(t.Search("CS2", c) && c.title == "The \"Big\" O" && c.prerequisites.size() == 1);
    r = load("CS1,\"never closed\n", t);
    CHECK(r.loaded == 0 && r.rejected == 1);
    const string blank(kMaxLines - 1, '\n');
    r = load(blank + "CS1,Last allowed line\n", t);
    CHECK(r.loaded == 1);
    r = load(blank + "\nCS1,One line too many\n", t);
    CHECK(r.loaded == 0 && t.Size() == 0 && r.messages.size() == 1);
}

int main() {
    testHashing();
    testSampleFile();
    testEmptyAndBlank();
    testMalformedRows();
    testDuplicates();
    testLineEndingsAndCase();
    testPrerequisiteBug();
    testCycles();
    testStudyOrder();
    testLargeChain();
    testQuotedFieldsAndLineLimit();

    cout << endl << (checks - failures) << " of " << checks << " checks passed." << endl;
    return failures == 0 ? 0 : 1;
}

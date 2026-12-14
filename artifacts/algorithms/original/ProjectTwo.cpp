//============================================================================
// Name        : ProjectTwo.cpp
// Author      : Joseph McDuffie
// Course      : CS 300 - Data Structures and Algorithms
// Description : ABCU advising assistance program. Loads course data from a
//               CSV file into a hash table, then lets an advisor print the
//               full course list in alphanumeric order or look up a single
//               course and its prerequisites. Hash table was the structure
//               recommended in Project One because course lookups (option 3)
//               are expected to happen far more often than printing the
//               whole list, and a hash table gives close to O(1) lookups.
//============================================================================

#include <iostream>
#include <fstream>
#include <sstream>
#include <string>
#include <vector>
#include <algorithm>
#include <limits>

using namespace std;

// Holds all of the data for a single course, built from one line of the
// input file (courseNumber, title, prereq1, prereq2, ...).
struct Course {
    string courseNumber;
    string title;
    vector<string> prerequisites;
};

// A simple hash table with separate chaining. Each bucket is a vector of
// Course objects so that collisions just get appended to the same bucket
// instead of overwriting anything.
class HashTable {

private:
    // number of buckets - a prime-ish number that's more than large enough
    // for a CS department's course catalog, keeps collisions rare
    static const unsigned int TABLE_SIZE = 179;

    vector<vector<Course>> buckets;

    // Turns a course number into a bucket index by summing the ASCII
    // value of each character and wrapping with modulo.
    unsigned int hash(string courseNumber) {
        unsigned int sum = 0;
        for (unsigned int i = 0; i < courseNumber.length(); i++) {
            sum += (unsigned int)courseNumber[i];
        }
        return sum % TABLE_SIZE;
    }

public:
    HashTable() {
        buckets.resize(TABLE_SIZE);
    }

    // Adds a course to its bucket. If the same course number is inserted
    // twice, the newer one overwrites the older one in-place.
    void Insert(Course course) {
        unsigned int index = hash(course.courseNumber);
        for (unsigned int i = 0; i < buckets[index].size(); i++) {
            if (buckets[index][i].courseNumber == course.courseNumber) {
                buckets[index][i] = course;
                return;
            }
        }
        buckets[index].push_back(course);
    }

    // Returns true and fills course if found, otherwise returns false.
    bool Search(string courseNumber, Course &course) {
        unsigned int index = hash(courseNumber);
        for (unsigned int i = 0; i < buckets[index].size(); i++) {
            if (buckets[index][i].courseNumber == courseNumber) {
                course = buckets[index][i];
                return true;
            }
        }
        return false;
    }

    // Pulls every course out of every bucket into one flat vector. The
    // hash table doesn't keep any order on its own, so this is the piece
    // that has to run before the course list can be sorted and printed.
    vector<Course> GetAllCourses() {
        vector<Course> allCourses;
        for (unsigned int i = 0; i < TABLE_SIZE; i++) {
            for (unsigned int j = 0; j < buckets[i].size(); j++) {
                allCourses.push_back(buckets[i][j]);
            }
        }
        return allCourses;
    }
};

// Trims leading/trailing whitespace and carriage returns so lines copied
// from Windows-formatted files don't break comparisons later on.
string trim(const string &str) {
    size_t first = str.find_first_not_of(" \t\r\n");
    if (first == string::npos) {
        return "";
    }
    size_t last = str.find_last_not_of(" \t\r\n");
    return str.substr(first, last - first + 1);
}

// Splits a line on commas into individual tokens.
vector<string> split(const string &line, char delimiter) {
    vector<string> tokens;
    stringstream ss(line);
    string token;
    while (getline(ss, token, delimiter)) {
        tokens.push_back(trim(token));
    }
    return tokens;
}

// Opens the given file, validates every line, and loads the valid courses
// into the hash table. Uses a two-pass approach: the first pass just
// collects every course number in the file so the second pass can confirm
// that every listed prerequisite actually belongs to a real course.
void loadCourses(string fileName, HashTable *courseTable) {

    ifstream file(fileName);

    if (!file.is_open()) {
        cout << "Error: could not open file " << fileName << endl;
        return;
    }

    vector<string> lines;
    string line;
    while (getline(file, line)) {
        if (trim(line).length() > 0) {
            lines.push_back(line);
        }
    }
    file.close();

    // Pass 1 - collect every course number that appears anywhere in the
    // file so prerequisites can be checked against a complete list.
    vector<string> allCourseNumbers;
    for (unsigned int i = 0; i < lines.size(); i++) {
        vector<string> tokens = split(lines[i], ',');
        if (tokens.size() >= 1 && tokens[0].length() > 0) {
            allCourseNumbers.push_back(tokens[0]);
        }
    }

    int coursesLoaded = 0;

    // Pass 2 - validate each line, build a Course, and insert it.
    for (unsigned int i = 0; i < lines.size(); i++) {

        vector<string> tokens = split(lines[i], ',');

        // every line needs at least a course number and a title
        if (tokens.size() < 2) {
            cout << "Error: line is missing course number or title -> " << lines[i] << endl;
            continue;
        }

        Course course;
        course.courseNumber = tokens[0];
        course.title = tokens[1];

        bool lineIsValid = true;
        for (unsigned int j = 2; j < tokens.size(); j++) {
            string prereq = tokens[j];

            // trailing commas in the input file (e.g. "MATH201,Discrete
            // Mathematics,,") leave behind empty tokens - these aren't
            // real prerequisites, so just skip them instead of treating
            // them as a missing course
            if (prereq.length() == 0) {
                continue;
            }

            bool prereqExists = false;
            for (unsigned int k = 0; k < allCourseNumbers.size(); k++) {
                if (allCourseNumbers[k] == prereq) {
                    prereqExists = true;
                    break;
                }
            }
            if (!prereqExists) {
                cout << "Error: prerequisite " << prereq << " for course "
                     << course.courseNumber << " does not exist in the file" << endl;
                lineIsValid = false;
            } else {
                course.prerequisites.push_back(prereq);
            }
        }

        if (!lineIsValid) {
            continue;
        }

        courseTable->Insert(course);
        coursesLoaded++;
    }

    cout << coursesLoaded << " courses loaded." << endl;
}

// Sorts and prints every course in alphanumeric order by course number.
void printCourseList(HashTable *courseTable) {

    vector<Course> courses = courseTable->GetAllCourses();

    if (courses.size() == 0) {
        cout << "No course data has been loaded yet." << endl;
        return;
    }

    sort(courses.begin(), courses.end(), [](const Course &a, const Course &b) {
        return a.courseNumber < b.courseNumber;
    });

    cout << "Here is a sample schedule:" << endl << endl;
    for (unsigned int i = 0; i < courses.size(); i++) {
        cout << courses[i].courseNumber << ", " << courses[i].title << endl;
    }
}

// Looks up a single course and prints its title along with the course
// numbers of its prerequisites.
void printCourseInfo(HashTable *courseTable, string courseNumber) {

    Course course;
    bool found = courseTable->Search(courseNumber, course);

    if (!found) {
        cout << "Course " << courseNumber << " was not found." << endl;
        return;
    }

    cout << course.courseNumber << ", " << course.title << endl;

    if (course.prerequisites.size() == 0) {
        cout << "Prerequisites: None" << endl;
        return;
    }

    cout << "Prerequisites: ";
    for (unsigned int i = 0; i < course.prerequisites.size(); i++) {
        cout << course.prerequisites[i];
        if (i < course.prerequisites.size() - 1) {
            cout << ", ";
        }
    }
    cout << endl;
}

// Converts a string to all uppercase so course number lookups aren't
// case-sensitive from the advisor's point of view.
string toUpper(string str) {
    for (unsigned int i = 0; i < str.length(); i++) {
        str[i] = toupper(str[i]);
    }
    return str;
}

int main() {

    HashTable courseTable;
    bool dataLoaded = false;
    string fileName;
    int choice = 0;

    cout << "Welcome to the course planner." << endl;

    while (choice != 9) {

        cout << endl;
        cout << "   1. Load Data Structure." << endl;
        cout << "   2. Print Course List." << endl;
        cout << "   3. Print Course." << endl;
        cout << "   9. Exit" << endl;
        cout << endl << "What would you like to do? ";

        // guard against a non-numeric entry crashing the input stream
        if (!(cin >> choice)) {
            cin.clear();
            cin.ignore(numeric_limits<streamsize>::max(), '\n');
            cout << "That is not a valid option." << endl;
            choice = 0;
            continue;
        }

        switch (choice) {

        case 1:
            cout << "What is the name of the file you would like to load? ";
            cin >> fileName;
            loadCourses(fileName, &courseTable);
            dataLoaded = true;
            break;

        case 2:
            if (!dataLoaded) {
                cout << "Please load the data first (option 1)." << endl;
            } else {
                printCourseList(&courseTable);
            }
            break;

        case 3: {
            if (!dataLoaded) {
                cout << "Please load the data first (option 1)." << endl;
                break;
            }
            string courseNumber;
            cout << "What course do you want to know about? ";
            cin >> courseNumber;
            printCourseInfo(&courseTable, toUpper(courseNumber));
            break;
        }

        case 9:
            cout << "Thank you for using the course planner!" << endl;
            break;

        default:
            cout << choice << " is not a valid option." << endl;
            break;
        }
    }

    return 0;
}

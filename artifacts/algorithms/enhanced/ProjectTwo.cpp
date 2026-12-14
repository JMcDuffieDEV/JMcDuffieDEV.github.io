//============================================================================
// Name        : ProjectTwo.cpp
// Author      : Joseph McDuffie
// Course      : CS 499 - Enhancement Two: Algorithms and Data Structures
//               (original program written for CS 300)
// Description : ABCU advising assistance program. Loads course data from a
//               CSV file into a hash table, then lets an advisor print the
//               course list, look up a course and its prerequisites, or
//               print a valid order to take every course in.
//
//               This file is only the menu. The hash table, validation and
//               prerequisite ordering are in CoursePlanner.hpp so they can
//               be tested without the console.
//
//               Build: g++ -std=c++17 -Wall -Wextra -O2 ProjectTwo.cpp -o planner
//============================================================================

#include <fstream>
#include <iostream>
#include <limits>
#include <string>

#include "CoursePlanner.hpp"

using namespace std;
using namespace planner;

// Prints every course in alphanumeric order by course number.
void printCourseList(const HashTable& courseTable) {
    vector<Course> courses = courseTable.GetAllCourses();

    if (courses.empty()) {
        cout << "No courses are loaded." << endl;
        return;
    }

    sort(courses.begin(), courses.end(), [](const Course& a, const Course& b) {
        return a.courseNumber < b.courseNumber;
    });

    cout << "Here is a sample schedule:" << endl << endl;
    for (size_t i = 0; i < courses.size(); i++) {
        cout << courses[i].courseNumber << ", " << courses[i].title << endl;
    }
}

// Looks up a single course and prints its title and prerequisites.
void printCourseInfo(const HashTable& courseTable, const string& courseNumber) {
    Course course;
    if (!courseTable.Search(courseNumber, course)) {
        cout << "Course " << courseNumber << " was not found." << endl;
        return;
    }

    cout << course.courseNumber << ", " << course.title << endl;

    if (course.prerequisites.empty()) {
        cout << "Prerequisites: None" << endl;
        return;
    }

    cout << "Prerequisites: ";
    for (size_t i = 0; i < course.prerequisites.size(); i++) {
        cout << course.prerequisites[i];
        if (i + 1 < course.prerequisites.size()) {
            cout << ", ";
        }
    }
    cout << endl;
}

// Prints the courses in an order where every prerequisite comes before the
// course that needs it.
void printStudyOrder(const vector<string>& studyOrder, const HashTable& courseTable) {
    if (studyOrder.empty()) {
        cout << "No courses are loaded." << endl;
        return;
    }
    cout << "A valid order to take the courses in:" << endl << endl;
    for (size_t i = 0; i < studyOrder.size(); i++) {
        Course course;
        courseTable.Search(studyOrder[i], course);
        cout << (i + 1) << ". " << course.courseNumber << ", " << course.title << endl;
    }
}

int main() {
    HashTable courseTable;
    vector<string> studyOrder;
    bool dataLoaded = false;
    int choice = 0;

    cout << "Welcome to the course planner." << endl;

    while (choice != 9) {
        cout << endl;
        cout << "   1. Load Data Structure." << endl;
        cout << "   2. Print Course List." << endl;
        cout << "   3. Print Course." << endl;
        cout << "   4. Print Study Order." << endl;
        cout << "   9. Exit" << endl;
        cout << endl << "What would you like to do? ";

        if (!(cin >> choice)) {
            // The original looped forever when input ended (for example a
            // closed pipe or Ctrl+Z). Stop instead.
            if (cin.eof()) {
                break;
            }
            cin.clear();
            cin.ignore(numeric_limits<streamsize>::max(), '\n');
            cout << "That is not a valid option." << endl;
            choice = 0;
            continue;
        }
        cin.ignore(numeric_limits<streamsize>::max(), '\n');

        switch (choice) {

        case 1: {
            cout << "What is the name of the file you would like to load? ";
            string fileName;
            getline(cin, fileName);
            fileName = Trim(fileName);

            ifstream file(fileName);
            if (!file.is_open()) {
                cout << "Error: could not open file " << fileName << endl;
                break;
            }

            LoadReport report = LoadCourses(file, courseTable);
            for (size_t i = 0; i < report.messages.size(); i++) {
                cout << report.messages[i] << endl;
            }
            if (report.linesRead == 0) {
                cout << "The file is empty." << endl;
            }
            cout << report.loaded << " courses loaded";
            if (report.rejected > 0) {
                cout << ", " << report.rejected << " rejected";
            }
            cout << "." << endl;
            studyOrder = report.studyOrder;
            dataLoaded = true;
            break;
        }

        case 2:
            if (!dataLoaded) {
                cout << "Please load the data first (option 1)." << endl;
            } else {
                printCourseList(courseTable);
            }
            break;

        case 3: {
            if (!dataLoaded) {
                cout << "Please load the data first (option 1)." << endl;
                break;
            }
            string courseNumber;
            cout << "What course do you want to know about? ";
            getline(cin, courseNumber);
            printCourseInfo(courseTable, ToUpper(Trim(courseNumber)));
            break;
        }

        case 4:
            if (!dataLoaded) {
                cout << "Please load the data first (option 1)." << endl;
            } else {
                printStudyOrder(studyOrder, courseTable);
            }
            break;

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

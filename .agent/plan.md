# Project Plan

Simple Personal Expense Tracker with light-green financial color motif, specific category colors (Red for Food, Blue for Transport, Orange for Shopping, Purple for Bills, Green for Salary/Income, etc.), Material 3 design, Total Spent card at the top, scrollable list of recent transactions, and a Floating Action Button (FAB) opening a BottomSheet to add an expense.

## Project Brief

# Project Brief: Personal Expense Tracker (MVP)

## Features
1. **Financial Dashboard & Summary**: Displays a top Total Spent summary card styled with a clean light-green financial color motif.
2. **Categorized Transactions Feed**: A scrollable list of recent transactions featuring distinct category color indicators (Red for Food, Blue for Transport, Orange for Shopping, Purple for Bills, Green for Salary/Income).
3. **Quick Add Expense Bottom Sheet**: A Floating Action Button (FAB) that opens an interactive BottomSheet to add new expenses or income entries instantly.
4. **Adaptive Multi-Pane Layout**: Responsive layout supporting various form factors (phones, foldables, tablets) using Compose Material Adaptive and Jetpack Navigation 3.

## High-Level Technical Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3 design system
- **Asynchronous Processing**: Kotlin Coroutines & StateFlow for state management
- **Navigation**: Jetpack Navigation 3 (state-driven navigation)
- **Adaptive Layouts**: Compose Material Adaptive library
- **Data & Persistence**: In-memory state management (No persistence layer required for MVP)

## Implementation Steps

### Task_1_CoreDataAndViewModel: Implement data models (Transaction, Category) and ExpenseViewModel with StateFlow for managing expenses and calculating total spent.
- **Status:** IN_PROGRESS
- **Acceptance Criteria:**
  - Transaction and Category models defined
  - ExpenseViewModel handles state and adding expenses correctly
  - Project builds successfully
- **StartTime:** 2026-11-06 13:52:26 EET

### Task_2_DashboardAndTransactionFeed: Implement Material 3 light-green financial theme, Dashboard screen with Total Spent card, and scrollable transaction feed with category-specific colors.
- **Status:** PENDING
- **Acceptance Criteria:**
  - Material 3 light-green theme applied
  - Dashboard displays Total Spent card accurately
  - Transaction feed renders items with category-specific colors
  - Project builds successfully

### Task_3_AddExpenseBottomSheet: Implement FAB and BottomSheet dialog for adding new expenses (title, amount, category), connected to ExpenseViewModel.
- **Status:** PENDING
- **Acceptance Criteria:**
  - FAB opens BottomSheet correctly
  - Form captures expense details and adds to state
  - Dashboard and transaction feed update immediately
  - Project builds successfully

### Task_4_RunAndVerify: Instruct critic_agent to verify application stability (no crashes), confirm alignment with user requirements, and report critical UI issues.
- **Status:** PENDING
- **Acceptance Criteria:**
  - make sure all existing tests pass
  - build pass
  - app does not crash
  - verified application stability and alignment with user requirements



Reference Solution (With Main Method) for sum of A and B
```java
import java.util.*;

public class Solution {
    public static int solve(int a, int b) {
        return a+b;
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        if (!sc.hasNextInt()) return;
        int a = sc.hasNextInt() ? sc.nextInt() : 0;
        int b = sc.hasNextInt() ? sc.nextInt() : 0;
        System.out.println(solve(a, b));
    }
}
```
__TestCases__

Input
```
1 1
```
Output
```
3
```

description
You are given an array of integers nums and an integer target, return indices of the two numbers such that they add up to target.

You may assume that each input would have exactly one solution, and you may not use the same element twice.

You can return the answer in any order.

 

**Example 1:**

Input: nums = [2,7,11,15], target = 9

Output: [0,1]

**Explanation:**

The sum of nums[0] and nums[1] is 2 + 7 = 9, which equals the target. Therefore, the indices [0, 1] are returned.

**Example 2:**

Input: nums = [3,2,4], target = 6

Output: [1,2]

**Explanation:**

The sum of nums[1] and nums[2] is 2 + 4 = 6, which equals the target. Therefore, the indices [1, 2] are returned.

**Example 3:**

Input: nums = [3,3], target = 6

Output: [0,1]

**Explanation:**

The sum of nums[0] and nums[1] is 3 + 3 = 6, which equals the target. Therefore, the indices [0, 1] are returned.

 

**Constraints:**

2 <= nums.length <= 10^4

-10^9 <= nums[i] <= 10^9

-10^9 <= target <= 10^9

*Only one valid answer exists.*
 

**Follow-up:** Can you come up with an algorithm that is less than O(n2) time complexity?

Reference Solution (With Main Method) for two sum
```java
import java.util.*;

public class Solution {
    public static int[] twoSum(int[] nums, int target) {
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < nums.length; i++) {
            int complement = target - nums[i];
            if (seen.containsKey(complement)) {
                return new int[]{seen.get(complement), i};
            }
            seen.put(nums[i], i);
        }
        return new int[0];
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        if (!sc.hasNextLine()) {
            return;
        }

        String arrayLine = sc.nextLine().trim();
        if (!sc.hasNextLine()) {
            return;
        }
        int target = Integer.parseInt(sc.nextLine().trim());

        String[] parts = arrayLine.isEmpty() ? new String[0] : arrayLine.split("\\s+");
        int[] nums = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            nums[i] = Integer.parseInt(parts[i]);
        }

        int[] ans = twoSum(nums, target);
        if (ans.length == 2) {
            System.out.println(ans[0] + " " + ans[1]);
        }
    }
}
```

__TestCases__

nums[] = [1,1,2,5]
target = 3
Input (first line array and second line is target)
```
1 1 2 5
3
```
Output
```
1 2
```

Input 1
```
2 7 11 15
9
```

Output:
```
0 1
```

Input 2
```
3 2 4
6
```

Output:
```
1 2
```

Input 3
```
3 3
6
```

Output:
```
0 1
```

Input 4
```
-3 4 3 90
0
```

Output:
```
0 2
```

3Sum

description
```
Given an integer array nums, return all the triplets [nums[i], nums[j], nums[k]] such that i != j, i != k, and j != k, and nums[i] + nums[j] + nums[k] == 0.

Notice that the solution set must not contain duplicate triplets.

 

**Example 1:**

**Input:** nums = [-1,0,1,2,-1,-4]

**Output:** [[-1,-1,2],[-1,0,1]]

**Explanation: **

nums[0] + nums[1] + nums[2] = (-1) + 0 + 1 = 0.
nums[1] + nums[2] + nums[4] = 0 + 1 + (-1) = 0.
nums[0] + nums[3] + nums[4] = (-1) + 2 + (-1) = 0.
The distinct triplets are [-1,0,1] and [-1,-1,2].

Notice that the order of the output and the order of the triplets does not matter.

**Example 2:**

**Input:** nums = [0,1,1]

**Output:** []

**Explanation:** The only possible triplet does not sum up to 0.

**Example 3:**

**Input:** nums = [0,0,0]

**Output:** [[0,0,0]]

**Explanation:** The only possible triplet sums up to 0.
 

**Constraints:**

3 <= nums.length <= 3000
-10^5 <= nums[i] <= 10^5
```

code
```
import java.util.*;

public class Solution {
    // Modified to find all unique triplets that sum up to 0
    public static List<List<Integer>> threeSum(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        
        // 1. Sort the array to handle duplicates and use two-pointer technique
        Arrays.sort(nums);
        
        for (int i = 0; i < nums.length - 2; i++) {
            // Skip duplicate values for the first element to ensure unique triplets
            if (i > 0 && nums[i] == nums[i - 1]) {
                continue;
            }
            
            int left = i + 1;
            int right = nums.length - 1;
            
            // 2. Use two pointers to find the remaining two elements
            while (left < right) {
                int sum = nums[i] + nums[left] + nums[right];
                
                if (sum == 0) {
                    result.add(Arrays.asList(nums[i], nums[left], nums[right]));
                    
                    // Skip duplicate values for the second element
                    while (left < right && nums[left] == nums[left + 1]) {
                        left++;
                    }
                    // Skip duplicate values for the third element
                    while (left < right && nums[right] == nums[right - 1]) {
                        right--;
                    }
                    
                    // Move both pointers inward after finding a valid triplet
                    left++;
                    right--;
                } else if (sum < 0) {
                    left++; // Sum is too small, move left pointer to increase sum
                } else {
                    right--; // Sum is too big, move right pointer to decrease sum
                }
            }
        }
        return result;
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        if (!sc.hasNextLine()) {
            return;
        }
        
        // Input format: A single line of space-separated integers
        // Example input: -1 0 1 2 -1 -4
        String arrayLine = sc.nextLine().trim();
        
        String[] parts = arrayLine.isEmpty() ? new String[0] : arrayLine.split("\\s+");
        int[] nums = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            nums[i] = Integer.parseInt(parts[i]);
        }
        
        List<List<Integer>> ans = threeSum(nums);
        
        // Print out all unique triplets found
        for (List<Integer> triplet : ans) {
            System.out.println(triplet.get(0) + " " + triplet.get(1) + " " + triplet.get(2));
        }
    }
}

```


Sample 1: Standard mix of positive and negative numbers

Input 1
-1 0 1 2 -1 -4

Expected Output:
-1 -1 2
-1 0 1

Use code with caution.
(Note: Even though -1 appears twice in the array, duplicates are skipped so that each unique combination is only printed once.)

Sample 2: No valid triplets exist

Input 2
0 1 1

Expected Output:
(Blank — nothing will print because the sum is 2, not 0)

Sample 3: All zeros

Input
0 0 0 0

Expected Output:
0 0 0

(Note: It only outputs one triplet because any other combination of three 0s would be a duplicate triplet.)

Sample 4: Multiple matching combinations

Input
-2 0 0 2 2

Expected Output:
-2 0 2

---

Missing Number

description
```
Given an array nums containing n distinct numbers in the range [0, n], return the only number in the range that is missing from the array.

**Example 1:**

**Input:** nums = [3,0,1]

**Output:** 2

**Explanation:**

n = 3 since there are 3 numbers, so all numbers are in the range [0,3]. 2 is the missing number in the range since it does not appear in nums.

**Example 2:**

**Input:** nums = [0,1]

**Output:** 2

**Explanation:**

n = 2 since there are 2 numbers, so all numbers are in the range [0,2]. 2 is the missing number in the range since it does not appear in nums.

**Example 3:**

**Input:** nums = [9,6,4,2,3,5,7,0,1]

**Output:** 8

**Explanation:**

n = 9 since there are 9 numbers, so all numbers are in the range [0,9]. 8 is the missing number in the range since it does not appear in nums.
```

constriants
0 <= nums.length <= n
0 <= n <= 10^6

code
```
import java.util.*;

public class Solution {
    // Finds the missing number in the range [0, n]
    public static int missingNumber(int[] nums) {
        int n = nums.length;
        
        // 1. Calculate the expected sum of numbers from 0 to n
        int expectedSum = n * (n + 1) / 2;
        
        // 2. Calculate the actual sum of the numbers in the array
        int actualSum = 0;
        for (int num : nums) {
            actualSum += num;
        }
        
        // 3. The difference is the missing number
        return expectedSum - actualSum;
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        if (!sc.hasNextLine()) {
            return;
        }
        
        // Input format: A single line of space-separated integers
        // Example input: 3 0 1
        String arrayLine = sc.nextLine().trim();
        
        String[] parts = arrayLine.isEmpty() ? new String[0] : arrayLine.split("\\s+");
        int[] nums = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            nums[i] = Integer.parseInt(parts[i]);
        }
        
        int ans = missingNumber(nums);
        System.out.println(ans);
    }
}

```


Sample Inputs & Expected Outputs

• Sample 1
	• Input: 3 0 1
	• Output: 2 (Array length n=3, missing number in range ([0,3]) is 2)
• Sample 2
	• Input: 0 1
	• Output: 2 (Array length n=2, missing number in range ([0,2]) is 2)
• Sample 3
	• Input: 9 6 4 2 3 5 7 0 1
	• Output: 8 (Array length n=9, missing number in range ([0,9]) is 8)
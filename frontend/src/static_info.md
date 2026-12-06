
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
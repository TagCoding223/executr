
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
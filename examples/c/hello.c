/* Text in and out with stdio. */

#include <stdio.h>
#include <string.h>

int main(void)
{
    char name[40];

    printf("What is your name? ");
    fgets(name, sizeof name, stdin);
    name[strcspn(name, "\n")] = '\0';
    printf("Hello, %s! %d times %d is %d.\n", name, 6, 7, 6 * 7);
    printf("Press Reset to go back to BASIC.\n");
    return 0;
}

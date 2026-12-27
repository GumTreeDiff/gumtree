#include <stdio.h>
#define MAX(a, b) ((a) > (b) ? (a) : (b))

typedef struct point { int x, y; } point;

/* The sum of the points. */
static int sum(const point *points, size_t n) {
    int total = 0;
    for (size_t i = 0; i < n; i++)
        total += MAX(points[i].x, points[i].y);
    switch (total) {
        case 0: return -1;
        default: break;
    }
    while (total > 100) total /= 2;
    return total;
}

int main(void) {
    point p[] = {{1, 2}, {3, 4}};
    printf("%d\n", sum(p, sizeof(p) / sizeof(p[0])));
    return 0;
}

#include "core/sim.h"
#include <cstdio>
int main(int argc, char** argv) {
    int method = argc > 1 ? atoi(argv[1]) : tb::M_YOSHIDA;
    int frames = argc > 2 ? atoi(argv[2]) : 3000;
    tb::Sim s;
    s.applyStable(0);
    s.method = method;
    s.removePlanet();
    for (int f = 0; f < frames; f++) s.advance(0.0075);
    for (int i = 0; i < tb::N; i++)
        printf("%.12f %.12f %.12f\n", s.body[i].p.x, s.body[i].p.y, s.body[i].p.z);
    return 0;
}

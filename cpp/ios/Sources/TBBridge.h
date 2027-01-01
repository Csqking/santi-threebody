// iOS 桥接头：把 C++ 的 tb::Sim 暴露成一组纯 C 函数，方便 Swift 直接调用
#ifndef TB_BRIDGE_H
#define TB_BRIDGE_H

#ifdef __cplusplus
extern "C" {
#endif

// 快照数组长度（double 个数）
#define TB_SNAP_LEN 44

void* tb_create(void);
void  tb_destroy(void* h);
void  tb_randomize(void* h);
void  tb_advance(void* h, double dt);
void  tb_apply_stable(void* h, int idx);
void  tb_spawn_planet(void* h);
void  tb_remove_planet(void* h);
void  tb_clear_trails(void* h);
void  tb_reset_epoch(void* h);

void tb_set_dim(void* h, int dim);
void tb_set_method(void* h, int method);
void tb_set_orbit(void* h, double r);
void tb_set_merging(void* h, int on);

// out 长度至少 TB_SNAP_LEN。布局见 TBBridge.cpp 顶部注释
void tb_snapshot(void* h, double* out, int len);

// body: 0/1/2 恒星，3 表示行星。outXY 长度 >= 2*cap，返回有效点数，head 返回环形缓冲头
int  tb_trail(void* h, int body, float* outXY, int cap, int* head);

int  tb_stable_count(void);
const char* tb_stable_name(int idx);
const char* tb_algo_name(int idx);
const char* tb_algo_good(int idx);

#ifdef __cplusplus
}
#endif

#endif

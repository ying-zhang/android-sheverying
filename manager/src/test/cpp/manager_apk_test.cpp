#include "../../main/jni/manager_apk.h"

#include <cstdlib>
#include <iostream>
#include <vector>

static int checks = 0;

static void check(bool condition, const char *description) {
    if (!condition) {
        std::cerr << "FAIL: " << description << '\n';
        std::exit(1);
    }
    ++checks;
}

int main() {
    using manager_apk::Query;
    using manager_apk::path_from_output;
    const std::string apk = "/data/app/cn.ying.sheverying-1/base.apk";
    const std::string modern_apk = "/data/app/~~random/cn.ying.sheverying-random==/base.apk";
    check(path_from_output("package:" + apk + "\n") == apk, "Nougat path");
    check(path_from_output("package:" + modern_apk) == modern_apk, "modern path without newline");
    check(path_from_output("package:" + apk + "\r\n") == apk, "CRLF");
    check(path_from_output("package:/data/app/pkg/split_config.apk\npackage:" + apk + "\n") == apk,
          "skip split APK and select base");
    check(path_from_output("warning\npackage:" + apk + "\n") == apk, "ignore unrelated lines");
    check(path_from_output("").empty(), "empty output");
    check(path_from_output("Unknown command: path\n").empty(), "unsupported cmd package path");
    check(path_from_output("package:/data/app/pkg/split.apk\n").empty(), "split alone is not base");
    check(path_from_output("package:relative/base.apk\n").empty(), "reject relative path");
    check(path_from_output("package:/base.apk\n").empty(), "reject root base path");
    check(path_from_output("package:" + apk + std::string(1, '\0') + "/base.apk\n").empty(),
          "reject embedded NUL");
    check(path_from_output("not-package:" + apk + "\n").empty(), "require exact output prefix");

    for (int api : {24, 25, 26, 30, 36}) {
        const auto preferred = api < 26 ? Query::Pm : Query::Cmd;
        const auto fallback = preferred == Query::Pm ? Query::Cmd : Query::Pm;
        std::vector<Query> calls;
        auto path = manager_apk::installed_path(api, [&](Query query) {
            calls.push_back(query);
            return "package:" + apk + "\n";
        });
        check(path == apk && calls == std::vector<Query>{preferred}, "preferred command succeeds");

        calls.clear();
        path = manager_apk::installed_path(api, [&](Query query) {
            calls.push_back(query);
            return query == preferred ? "Unknown command: path\n" : "package:" + apk + "\n";
        });
        check(path == apk && calls == std::vector<Query>({preferred, fallback}),
              "unsupported preferred command falls back");

        calls.clear();
        path = manager_apk::installed_path(api, [&](Query query) {
            calls.push_back(query);
            return std::string();
        });
        check(path.empty() && calls == std::vector<Query>({preferred, fallback}),
              "both queries fail without inventing a path");
    }
    std::cout << checks << " native package lookup checks passed\n";
}

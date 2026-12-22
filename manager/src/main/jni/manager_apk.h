#pragma once

#include <string>

namespace manager_apk {

enum class Query { Cmd, Pm };

inline std::string path_from_output(const std::string &response) {
    size_t offset = 0;
    while (offset < response.size()) {
        const size_t end = response.find('\n', offset);
        std::string line = response.substr(offset, end == std::string::npos ? end : end - offset);
        if (!line.empty() && line.back() == '\r') line.pop_back();
        if (line.compare(0, 8, "package:") == 0) {
            const auto path = line.substr(8);
            if (path.size() > 9 && path.front() == '/' &&
                path.find('\0') == std::string::npos &&
                path.compare(path.size() - 9, 9, "/base.apk") == 0) return path;
        }
        if (end == std::string::npos) break;
        offset = end + 1;
    }
    return {};
}

template<typename QueryOutput>
std::string installed_path(int api_level, QueryOutput query_output) {
    // Nougat's pm implements path itself; cmd package does not provide it on
    // all supported releases/ROMs. Keep a fallback for vendor differences.
    const Query first = api_level < 26 ? Query::Pm : Query::Cmd;
    auto path = path_from_output(query_output(first));
    if (!path.empty()) return path;
    return path_from_output(query_output(first == Query::Pm ? Query::Cmd : Query::Pm));
}

} // namespace manager_apk

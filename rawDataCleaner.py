def main():
    input_file = "CSCourses_Raw.txt"
    output_file = "CSCourses_List.txt"
    
    try:
        with open(input_file, 'r', encoding='utf-8') as infile:
            lines = infile.readlines()
        
        with open(output_file, 'w', encoding='utf-8') as outfile:
            
            # Extraction Logic
            line_iter = iter(lines)
            for line in line_iter:  # iterates lines
                line = line.strip()
                
                if "<h4>" in line:  # Course Title Line
                    outfile.write(line + "\n")

                    # Skip the next two lines by advancing the iterator
                    next(line_iter, None)
                    next(line_iter, None)
                    
                    # Read and write the description line
                    description_line = next(line_iter, "").strip()
                    description_line = "Course Description: " + description_line[description_line.index("</b>")+5:]
                    outfile.write(description_line)

                    # Read and write antireqs
                    next(line_iter, None)
                    outfile.write(next(line_iter, None))

                    # Read and write Extra info
                    next(line_iter, None)
                    outfile.write(next(line_iter, None))

                    #Read and write prereqs
                    for i in range(38):
                        next(line_iter, None)
                    
                    outfile.write(next(line_iter, None))




                    outfile.write("\n\n")
                    
                        
                        
        print(f"Successfully read from {input_file} and wrote to {output_file}.")
        
    except FileNotFoundError:
        print(f"Error: Could not find {input_file}.")
    except Exception as e:
        print(f"An unexpected error occurred: {e}")

if __name__ == "__main__":
    main()
